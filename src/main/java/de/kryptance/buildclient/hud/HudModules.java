package de.kryptance.buildclient.hud;

import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.setting.BooleanSetting;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The simple HUD parts, taken over from BuildView. */
public final class HudModules {

    /** MiniHUD already shows position and direction, so ours start switched off then. */
    private static final boolean MINIHUD = FabricLoader.getInstance().isModLoaded("minihud");

    private HudModules() {
    }

    private static int placed;
    private static int broken;

    public static void register(ModuleManager modules) {
        countBlocks();
        modules.add(new de.kryptance.buildclient.module.ActionModule(de.kryptance.buildclient.module.Category.HUD, "Copy coordinates",
                "Copies your position, so you can paste it in the chat or a note. Works best as a hotkey.", () -> {
            Minecraft mc = Minecraft.getInstance();
            BlockPos pos = mc.player.blockPosition();
            mc.keyboardHandler.setClipboard(pos.getX() + " " + pos.getY() + " " + pos.getZ());
            de.kryptance.buildclient.util.Feedback.show("Copied " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
        }));
        modules.add(new Coordinates());
        modules.add(new Facing());
        modules.add(new Speed());
        modules.add(new Info());
    }

    /** Counts only what you do yourself: a block you clicked with a block in hand that really appeared, and blocks you broke. */
    private static void countBlocks() {
        BlockPos[] pending = new BlockPos[1];
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide() && player.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.BlockItem) {
                BlockPos at = hit.getBlockPos();
                pending[0] = level.getBlockState(at).canBeReplaced() ? at : at.relative(hit.getDirection());
                if (!level.getBlockState(pending[0]).canBeReplaced()) {
                    pending[0] = null;
                }
            }
            return net.minecraft.world.InteractionResult.PASS;
        });
        net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> broken++);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (pending[0] != null && mc.level != null) {
                if (!mc.level.getBlockState(pending[0]).canBeReplaced()) {
                    placed++;
                }
                pending[0] = null;
            }
        });
    }

    private static final class Coordinates extends HudModule {
        private final BooleanSetting biome = add(new BooleanSetting("Biome", "Shows the biome you stand in.", false));
        private final BooleanSetting chunk = add(new BooleanSetting("Chunk", "Shows the chunk and your place inside it.", false));
        private final BooleanSetting nether = add(new BooleanSetting("Nether coords",
                "Also shows the matching position in the Nether or Overworld.", true));

        Coordinates() {
            super("Coordinates", "Your position.", 0, 0.12);
            setEnabled(!MINIHUD);
        }

        @Override
        protected List<Line> lines(Minecraft mc) {
            List<Line> lines = new ArrayList<>();
            BlockPos pos = mc.player.blockPosition();
            lines.add(Line.of(String.format("XYZ: %d / %d / %d", pos.getX(), pos.getY(), pos.getZ())));
            String dimension = mc.level.dimension().identifier().getPath();
            if (nether.get() && dimension.equals("overworld")) {
                lines.add(Line.of(String.format("Nether: %d / %d", Math.floorDiv(pos.getX(), 8), Math.floorDiv(pos.getZ(), 8))));
            } else if (nether.get() && dimension.equals("the_nether")) {
                lines.add(Line.of(String.format("Overworld: %d / %d", pos.getX() * 8, pos.getZ() * 8)));
            }
            if (biome.get()) {
                String name = mc.level.getBiome(pos).unwrapKey().map(k -> k.identifier().getPath()).orElse("unknown").replace('_', ' ');
                lines.add(Line.of("Biome: " + Character.toUpperCase(name.charAt(0)) + name.substring(1)));
            }
            if (chunk.get()) {
                lines.add(Line.of(String.format("Chunk: %d / %d, in chunk: %d / %d", pos.getX() >> 4, pos.getZ() >> 4, pos.getX() & 15, pos.getZ() & 15)));
            }
            return lines;
        }
    }

    private static final class Facing extends HudModule {
        private static final String[] NAMES = {"South (+Z)", "West (-X)", "North (-Z)", "East (+X)"};

        private final BooleanSetting angle = add(new BooleanSetting("Exact angle", "Also shows the exact angle, for lining things up.", true));

        Facing() {
            super("Facing", "The direction you look in.", 0, 0.2);
            setEnabled(!MINIHUD);
        }

        @Override
        protected List<Line> lines(Minecraft mc) {
            int index = Math.floorMod(Math.round(mc.player.getYRot() / 90f), 4);
            String text = "Facing: " + NAMES[index];
            if (angle.get()) {
                text += String.format(Locale.ROOT, "  %.1f / %.1f", net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot()), mc.player.getXRot());
            }
            return List.of(Line.of(text));
        }
    }

    private static final class Speed extends HudModule {
        private double lastX;
        private double lastZ;
        private double speed;

        Speed() {
            super("Speed", "How fast you move, in blocks per second.", 0, 0.25);
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            double moved = Math.hypot(mc.player.getX() - lastX, mc.player.getZ() - lastZ) * 20;
            lastX = mc.player.getX();
            lastZ = mc.player.getZ();
            speed = speed * 0.7 + Math.min(moved, 200) * 0.3;
        }

        @Override
        protected List<Line> lines(Minecraft mc) {
            var player = mc.player;
            String how = player.isFallFlying() ? "elytra" : player.isPassenger() ? "riding" : player.getAbilities().flying ? "flying"
                    : player.isSwimming() ? "swimming" : player.isSprinting() ? "sprinting" : "walking";
            return List.of(Line.of(String.format(Locale.ROOT, "Speed: %.1f b/s (%s)", speed, how)));
        }
    }

    private static final class Info extends HudModule {
        private final long start = System.currentTimeMillis();
        private final BooleanSetting time = add(new BooleanSetting("Game time", "Shows the time of day.", true));
        private final BooleanSetting session = add(new BooleanSetting("Session", "Shows how long the game is running.", true));
        private final BooleanSetting blocks = add(new BooleanSetting("Blocks", "Shows how many blocks you placed and broke since the game started.", true));

        Info() {
            super("FPS & time", "FPS, time of day and how long you have been playing.", 1, 0);
        }

        @Override
        protected List<Line> lines(Minecraft mc) {
            List<Line> lines = new ArrayList<>();
            lines.add(Line.of(mc.getFps() + " FPS"));
            if (time.get()) {
                long minutes = (mc.level.getDayTime() % 24000 + 6000) % 24000 * 60 / 1000;
                lines.add(Line.of(String.format("Time: %02d:%02d", minutes / 60, minutes % 60)));
            }
            if (session.get()) {
                long minutes = (System.currentTimeMillis() - start) / 60000;
                lines.add(Line.of(String.format("Session: %d:%02d h", minutes / 60, minutes % 60)));
            }
            if (blocks.get() && placed + broken > 0) {
                lines.add(Line.of(String.format(Locale.ROOT, "Placed %,d, broken %,d", placed, broken)));
            }
            return lines;
        }
    }
}
