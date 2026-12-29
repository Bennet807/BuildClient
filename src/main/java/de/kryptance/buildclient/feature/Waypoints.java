package de.kryptance.buildclient.feature;

import de.kryptance.buildclient.feature.WorldData.Waypoint;
import de.kryptance.buildclient.gui.WaypointScreen;
import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.module.ToggleModule;
import de.kryptance.buildclient.setting.BooleanSetting;
import de.kryptance.buildclient.setting.NumberSetting;
import de.kryptance.buildclient.util.Feedback;
import de.kryptance.buildclient.util.Look;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Shows the waypoints of this world. Only markers, no path finding. */
public final class Waypoints extends ToggleModule implements HudLayer {

    public static final int[] COLORS = {0xFF4C8DFF, 0xFF6BDB7B, 0xFFFFD24C, 0xFFFF8C4C, 0xFFFF6B6B, 0xFFB36CFF, 0xFF4CD6D6, 0xFFE8ECF2};

    private static final String OVERWORLD = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";

    private final BooleanSetting otherSide = add(new BooleanSetting("Nether link",
            "In the Nether, also shows where your Overworld waypoints are, and the other way round. Good for linking portals.", true));
    private final NumberSetting range = add(new NumberSetting("Max distance", "Hides waypoints further away. 0 shows all.", 0, 0, 10000, 100));
    private final BooleanSetting deathPoint = add(new BooleanSetting("Death point", "Sets a waypoint where you died. It goes away when you get back there.", true));
    private final BooleanSetting behind = add(new BooleanSetting("Behind you", "Waypoints behind you show at the side of the screen, with an arrow. Only the nearest few.", true));
    private boolean wasDead;

    private Waypoints() {
        super(Category.PLACES, "Show waypoints", "Shows your waypoints in the world.");
        setEnabled(true);
    }

    static void register(ModuleManager modules) {
        modules.add(new ActionModule(Category.PLACES, "Waypoint here", "Saves the place where you stand.", () -> add("")));
        modules.add(new ActionModule(Category.PLACES, "Waypoint at block", "Saves the block you look at, up to 128 blocks away.", Waypoints::addLooked));
        modules.add(new ActionModule(Category.PLACES, "Waypoint list", "Name, colour, hide or delete your waypoints.",
                () -> Minecraft.getInstance().setScreen(new WaypointScreen(Minecraft.getInstance().screen))));
        modules.add(new Waypoints());
    }

    public static void add(String name) {
        WorldData data = WorldData.get();
        if (data == null) {
            Feedback.show("Waypoints don't work in replays");
            return;
        }
        Waypoint waypoint = atPlayer(name.isBlank() ? "Waypoint " + (data.waypoints.size() + 1) : name);
        waypoint.color = COLORS[data.waypoints.size() % COLORS.length];
        data.waypoints.add(waypoint);
        data.save();
        Feedback.show("Saved \"" + waypoint.name + "\"");
    }

    private static void addLooked() {
        WorldData data = WorldData.get();
        if (data == null) {
            Feedback.show("Waypoints don't work in replays");
            return;
        }
        if (Look.hit(128) == null) {
            Feedback.show("Look at a block first");
            return;
        }
        Waypoint waypoint = at(Look.block(128).above(), "Waypoint " + (data.waypoints.size() + 1));
        waypoint.color = COLORS[data.waypoints.size() % COLORS.length];
        data.waypoints.add(waypoint);
        data.save();
        Feedback.show("Saved \"" + waypoint.name + "\" at the block you look at");
    }

    private static Waypoint atPlayer(String name) {
        return at(Minecraft.getInstance().player.blockPosition(), name);
    }

    private static Waypoint at(BlockPos pos, String name) {
        Waypoint waypoint = new Waypoint();
        waypoint.name = name;
        waypoint.dimension = WorldData.dimension();
        waypoint.x = pos.getX();
        waypoint.y = pos.getY();
        waypoint.z = pos.getZ();
        return waypoint;
    }

    @Override
    public void tick() {
        boolean dead = Minecraft.getInstance().player.isDeadOrDying();
        WorldData data = WorldData.get();
        if (dead && !wasDead && deathPoint.get() && data != null) {
            data.waypoints.removeIf(w -> w.death);
            Waypoint waypoint = atPlayer("Last death");
            waypoint.death = true;
            waypoint.color = 0xFFFF6B6B;
            data.waypoints.add(waypoint);
            data.save();
        }
        wasDead = dead;
        // You got your things back, so the death point is done.
        if (!dead && data != null && data.waypoints.removeIf(w -> w.death && w.dimension.equals(WorldData.dimension())
                && Minecraft.getInstance().player.blockPosition().distSqr(new BlockPos(w.x, w.y, w.z)) < 9)) {
            data.save();
            Feedback.show("Death point reached, removed it");
        }
    }

    @Override
    public void render(GuiGraphics graphics) {
        WorldData data = WorldData.get();
        if (data == null) {
            return;
        }
        String here = WorldData.dimension();
        int shownBehind = 0;
        Vec3 player = Minecraft.getInstance().player.position();
        java.util.List<Waypoint> sorted = new java.util.ArrayList<>(data.waypoints);
        sorted.removeIf(w -> w.hidden);
        sorted.sort(java.util.Comparator.comparingDouble(w -> {
            Vec3 p = positionIn(here, w);
            return p == null ? Double.MAX_VALUE : p.distanceToSqr(player);
        }));
        for (Waypoint waypoint : sorted) {
            Vec3 pos = waypoint.hidden ? null : positionIn(here, waypoint);
            if (pos == null) {
                continue;
            }
            double distance = pos.distanceTo(Minecraft.getInstance().player.position());
            if (range.get() > 0 && distance > range.get()) {
                continue;
            }
            String name = here.equals(waypoint.dimension) ? waypoint.name
                    : waypoint.name + (here.equals(NETHER) ? " (Overworld)" : " (Nether)");
            // Only the three nearest go to the side of the screen, so it stays readable.
            int slot = -1;
            if (behind.get() && shownBehind < 3 && isBehind(pos)) {
                slot = shownBehind++;
            }
            Marker.draw(graphics, pos, name + "  " + (int) distance + "m", waypoint.color, slot);
        }
    }

    private static boolean isBehind(Vec3 pos) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        return pos.subtract(camera.position()).dot(new Vec3(camera.forwardVector())) <= 0.05;
    }

    /** @return null if the waypoint has no place in this dimension */
    private Vec3 positionIn(String here, Waypoint w) {
        if (here.equals(w.dimension)) {
            return new Vec3(w.x + 0.5, w.y + 1, w.z + 0.5);
        }
        if (otherSide.get() && here.equals(NETHER) && OVERWORLD.equals(w.dimension)) {
            return new Vec3(Math.floorDiv(w.x, 8) + 0.5, Math.clamp(w.y, 1, 120), Math.floorDiv(w.z, 8) + 0.5);
        }
        if (otherSide.get() && here.equals(OVERWORLD) && NETHER.equals(w.dimension)) {
            return new Vec3(w.x * 8 + 0.5, w.y + 1, w.z * 8 + 0.5);
        }
        return null;
    }
}
