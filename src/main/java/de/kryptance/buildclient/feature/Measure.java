package de.kryptance.buildclient.feature;

import de.kryptance.buildclient.compat.ReplayState;
import de.kryptance.buildclient.hud.HudModule;
import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.util.Feedback;
import de.kryptance.buildclient.util.Look;
import de.kryptance.buildclient.feature.WorldData.SavedBox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Measures a box between two blocks. Until the second one is set, the box follows your view. Boxes can be kept per world. */
public final class Measure extends HudModule implements HudLayer {

    private static final double REACH = 128;

    private BlockPos first;
    private BlockPos second;
    private String dimension;

    private Measure() {
        super("Measurement", "Shows the result of the measuring tool.", 0.5, 0.1);
        setEnabled(true);
    }

    static void register(ModuleManager modules) {
        Measure measure = new Measure();
        modules.add(new ActionModule(Category.TOOLS, "Measure", "Look at a block and click here, then do the same for the other corner. Works best as a hotkey.",
                measure::nextPoint));
        modules.add(new ActionModule(Category.TOOLS, "Clear measurement", "Removes the measured box.", () -> measure.first = null))
                .visibleWhen(() -> measure.first != null);
        modules.add(new ActionModule(Category.TOOLS, "Keep measurement", "Keeps the measured box in this world, so you still see it later.",
                measure::keep)).visibleWhen(() -> measure.second != null);
        modules.add(new ActionModule(Category.TOOLS, "Remove kept box", "Removes the kept box you look at, or the nearest one.",
                measure::removeKept)).visibleWhen(() -> WorldData.get() != null && !WorldData.get().boxes.isEmpty());
        modules.add(measure);
    }

    private void nextPoint() {
        if (Look.hit(REACH) == null) {
            Feedback.show("Look at a block first");
            return;
        }
        BlockPos pos = Look.block(REACH);
        if (first == null || second != null) {
            first = pos;
            second = null;
            dimension = WorldData.dimension();
            Feedback.show("First corner set. Now look at the other corner and measure again.");
        } else {
            second = pos;
            Feedback.show(String.join(", ", text(second)));
        }
    }

    private void keep() {
        WorldData data = WorldData.get();
        if (data == null || first == null || second == null) {
            Feedback.show("Measure a box first");
            return;
        }
        SavedBox box = new SavedBox();
        box.name = "Box " + (data.boxes.size() + 1);
        box.dimension = dimension;
        box.x1 = first.getX();
        box.y1 = first.getY();
        box.z1 = first.getZ();
        box.x2 = second.getX();
        box.y2 = second.getY();
        box.z2 = second.getZ();
        data.boxes.add(box);
        data.save();
        first = null;
        Feedback.show("Kept \"" + box.name + "\"");
    }

    private void removeKept() {
        WorldData data = WorldData.get();
        if (data == null || data.boxes.isEmpty()) {
            return;
        }
        Vec3 at = Vec3.atCenterOf(Look.block(REACH));
        SavedBox nearest = null;
        double best = Double.MAX_VALUE;
        for (SavedBox box : data.boxes) {
            double d = aabb(box).distanceToSqr(at);
            if (box.dimension.equals(WorldData.dimension()) && d < best) {
                best = d;
                nearest = box;
            }
        }
        if (nearest == null) {
            Feedback.show("No kept box in this dimension");
            return;
        }
        data.boxes.remove(nearest);
        data.save();
        Feedback.show("Removed \"" + nearest.name + "\"");
    }

    private static AABB aabb(SavedBox box) {
        return AABB.encapsulatingFullBlocks(new BlockPos(box.x1, box.y1, box.z1), new BlockPos(box.x2, box.y2, box.z2));
    }

    private BlockPos end() {
        return second != null ? second : Look.block(REACH);
    }

    private List<String> text(BlockPos end) {
        long x = Math.abs(end.getX() - first.getX()) + 1;
        long y = Math.abs(end.getY() - first.getY()) + 1;
        long z = Math.abs(end.getZ() - first.getZ()) + 1;
        List<String> lines = new ArrayList<>(List.of(x + " x " + z + " blocks, " + y + " high",
                String.format(Locale.ROOT, "Area %,d, volume %,d", x * z, x * y * z),
                String.format(Locale.ROOT, "Distance %.1f", Math.sqrt(first.distSqr(end)))));
        if (x > 1 && z > 1) {
            // A one block thick wall around the floor, corners counted once.
            lines.add(String.format(Locale.ROOT, "Wall around: %,d blocks per layer", 2 * (x + z) - 4));
        }
        lines.add(middle("X", first.getX(), end.getX()) + "  " + middle("Z", first.getZ(), end.getZ()));
        return lines;
    }

    /** The middle on one axis. An even width has two middle blocks. */
    private static String middle(String axis, int a, int b) {
        int low = Math.min(a, b);
        int high = Math.max(a, b);
        int sum = low + high;
        return "Middle " + axis + ": " + (sum % 2 == 0 ? String.valueOf(sum / 2) : Math.floorDiv(sum, 2) + "/" + (Math.floorDiv(sum, 2) + 1));
    }

    @Override
    public void tick() {
        drawKept();
        if (first != null && !WorldData.dimension().equals(dimension)) {
            first = null;
        }
        if (first == null || ReplayState.inReplay()) {
            return;
        }
        try (var ignored = Minecraft.getInstance().collectPerTickGizmos()) {
            Gizmos.cuboid(AABB.encapsulatingFullBlocks(first, end()).inflate(0.01),
                    GizmoStyle.strokeAndFill(0xFF4C8DFF, 3, 0x204C8DFF)).setAlwaysOnTop();
        }
    }

    private void drawKept() {
        WorldData data = WorldData.get();
        if (data == null || data.boxes.isEmpty()) {
            return;
        }
        String here = WorldData.dimension();
        try (var ignored = Minecraft.getInstance().collectPerTickGizmos()) {
            for (SavedBox box : data.boxes) {
                if (box.dimension.equals(here)) {
                    Gizmos.cuboid(aabb(box).inflate(0.01), GizmoStyle.stroke(0xFFFFD24C, 2));
                }
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics) {
        WorldData data = WorldData.get();
        if (data == null) {
            return;
        }
        String here = WorldData.dimension();
        Vec3 player = Minecraft.getInstance().player.position();
        for (SavedBox box : data.boxes) {
            AABB aabb = aabb(box);
            Vec3 top = new Vec3(aabb.getCenter().x, aabb.maxY + 0.5, aabb.getCenter().z);
            if (box.dimension.equals(here) && top.distanceTo(player) < 160) {
                int x = Math.abs(box.x2 - box.x1) + 1;
                int y = Math.abs(box.y2 - box.y1) + 1;
                int z = Math.abs(box.z2 - box.z1) + 1;
                Marker.draw(graphics, top, box.name + "  " + x + "x" + z + ", " + y + " high", 0xFFFFD24C);
            }
        }
    }

    @Override
    protected List<Line> lines(Minecraft mc) {
        return first == null ? List.of() : text(end()).stream().map(Line::of).toList();
    }
}
