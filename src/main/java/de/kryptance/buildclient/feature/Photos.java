package de.kryptance.buildclient.feature;

import com.mojang.blaze3d.platform.NativeImage;
import de.kryptance.buildclient.BuildClient;
import de.kryptance.buildclient.feature.WorldData.PhotoSpot;
import de.kryptance.buildclient.gui.PhotoScreen;
import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.Module;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.util.Feedback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Stream;

/** Photos of a build from always the same place, to compare them later. */
public final class Photos extends Module implements HudLayer {

    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    /** The spot the player wants to walk to, or null. */
    private static PhotoSpot guide;
    private static PhotoSpot shooting;
    private static int shootTicks;
    private static boolean guiWasHidden;

    private Photos() {
        super(Category.PROJECT, "Photo guide", "Off. Start it in the photo list with \"Go there\".");
        visibleWhen(() -> guide != null);
    }

    static void register(ModuleManager modules) {
        modules.add(new ActionModule(Category.PROJECT, "New photo spot", "Takes a photo and remembers where you stand and look. Come back later for the next one.",
                () -> create("")));
        modules.add(new ActionModule(Category.PROJECT, "Photo list", "Take the next photo, compare before and after, or make a video.",
                () -> Minecraft.getInstance().setScreen(new PhotoScreen(Minecraft.getInstance().screen))));
        modules.add(new Photos());
    }

    public static void create(String name) {
        WorldData data = WorldData.get();
        if (data == null) {
            Feedback.show("Photo spots don't work in replays");
            return;
        }
        var player = Minecraft.getInstance().player;
        PhotoSpot spot = new PhotoSpot();
        spot.name = name.isBlank() ? "Photo spot " + (data.photoSpots.size() + 1) : name;
        spot.dimension = WorldData.dimension();
        spot.x = player.getX();
        spot.y = player.getY();
        spot.z = player.getZ();
        spot.yaw = player.getYRot();
        spot.pitch = player.getXRot();
        spot.folder = WorldData.currentName() + "/" + spot.name.replaceAll("[^A-Za-z0-9 _-]", "_") + " " + LocalDateTime.now().format(NAME);
        data.photoSpots.add(spot);
        data.save();
        shoot(spot);
    }

    public static Path folder(PhotoSpot spot) {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots").resolve("progress").resolve(spot.folder);
    }

    /** Oldest first. */
    public static List<Path> photos(PhotoSpot spot) {
        try (Stream<Path> files = Files.list(folder(spot))) {
            return files.filter(f -> f.getFileName().toString().endsWith(".png")).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    public static void guideTo(PhotoSpot spot) {
        guide = spot;
        Feedback.show("Walk to the marker. The photo is taken by itself when you stand in the right place.");
    }

    private static double distance(PhotoSpot spot) {
        return new Vec3(spot.x, spot.y, spot.z).distanceTo(Minecraft.getInstance().player.position());
    }

    private static void shoot(PhotoSpot spot) {
        shooting = spot;
        shootTicks = 0;
    }

    /** A switch that only shows up while the guide is on, so it can be cancelled. */
    @Override
    public void activate() {
        guide = null;
    }

    @Override
    public boolean isEnabled() {
        return guide != null;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        WorldData data = WorldData.get();
        if (guide != null && (data == null || !data.photoSpots.contains(guide))) {
            guide = null;
        }
        if (guide != null && shooting == null && mc.screen == null && guide.dimension.equals(WorldData.dimension()) && distance(guide) < 0.35) {
            shoot(guide);
            guide = null;
        }
        if (shooting == null) {
            return;
        }
        // A few ticks, so the picture is drawn once without HUD and with the exact view.
        if (shootTicks++ == 0) {
            mc.setScreen(null);
            guiWasHidden = mc.options.hideGui;
            mc.options.hideGui = true;
            mc.player.setYRot(shooting.yaw);
            mc.player.setXRot(shooting.pitch);
        } else if (shootTicks > 4) {
            PhotoSpot spot = shooting;
            shooting = null;
            Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> save(image, spot));
            mc.options.hideGui = guiWasHidden;
        }
    }

    private static void save(NativeImage image, PhotoSpot spot) {
        Util.ioPool().execute(() -> {
            boolean ok = false;
            try (image) {
                Files.createDirectories(folder(spot));
                image.writeToFile(folder(spot).resolve(LocalDateTime.now().format(NAME) + ".png"));
                ok = true;
            } catch (IOException e) {
                BuildClient.LOGGER.error("Could not save the photo", e);
            }
            String message = ok ? "Photo saved for \"" + spot.name + "\"" : "The photo could not be saved";
            Minecraft.getInstance().execute(() -> Feedback.show(message));
        });
    }

    /** Puts all photos of a spot into one video with ffmpeg, half a second each. */
    public static void video(PhotoSpot spot) {
        List<Path> photos = photos(spot);
        if (photos.size() < 2) {
            Feedback.show("You need at least two photos for a video");
            return;
        }
        Path folder = folder(spot);
        Util.ioPool().execute(() -> {
            String message;
            try {
                StringBuilder list = new StringBuilder();
                for (Path photo : photos) {
                    list.append("file '").append(photo.getFileName()).append("'\nduration 0.5\n");
                }
                // ffmpeg ignores the last duration unless the file is named again.
                list.append("file '").append(photos.getLast().getFileName()).append("'\n");
                Path listFile = folder.resolve("photos.txt");
                Files.writeString(listFile, list);
                Process process = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "concat", "-i", "photos.txt",
                        "-vf", "scale=1920:1080:force_original_aspect_ratio=decrease,pad=1920:1080:(ow-iw)/2:(oh-ih)/2,fps=30",
                        "-pix_fmt", "yuv420p", "progress.mp4").directory(folder.toFile())
                        .redirectErrorStream(true).redirectOutput(folder.resolve("ffmpeg.log").toFile()).start();
                boolean ok = process.waitFor() == 0;
                Files.deleteIfExists(listFile);
                message = ok ? "Video saved: progress.mp4" : "The video failed, see ffmpeg.log in the photo folder";
            } catch (IOException e) {
                message = "ffmpeg was not found, it is needed for videos";
            } catch (InterruptedException e) {
                return;
            }
            String result = message;
            Minecraft.getInstance().execute(() -> Feedback.show(result));
        });
    }

    @Override
    public void render(GuiGraphics graphics) {
        if (guide != null && WorldData.get() != null && guide.dimension.equals(WorldData.dimension())) {
            Marker.draw(graphics, new Vec3(guide.x, guide.y, guide.z),
                    String.format(java.util.Locale.ROOT, "%s  %.1fm", guide.name, distance(guide)), 0xFF6BDB7B);
        }
    }
}
