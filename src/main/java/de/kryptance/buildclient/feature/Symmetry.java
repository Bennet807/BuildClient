package de.kryptance.buildclient.feature;

import de.kryptance.buildclient.compat.ReplayState;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.ToggleModule;
import de.kryptance.buildclient.setting.BooleanSetting;
import de.kryptance.buildclient.setting.EnumSetting;
import de.kryptance.buildclient.setting.NumberSetting;
import de.kryptance.buildclient.util.Feedback;
import de.kryptance.buildclient.util.Look;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** A mirror line through your build. Shows where the block you are about to place belongs on the other side. */
public final class Symmetry extends ToggleModule {

    public enum Direction {
        NORTH_SOUTH("north-south"), EAST_WEST("east-west"), BOTH("both"), TURN("turn 4 times");

        private final String label;

        Direction(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final int LINE = 0xFFFF6BD6;
    private static final int GHOST = 0xFF6BDB7B;

    private final EnumSetting<Direction> direction = add(new EnumSetting<>("Line", "Direction of the mirror line. Click to change it.", Direction.NORTH_SOUTH));
    private final BooleanSetting between = add(new BooleanSetting("Between blocks",
            "On: the line runs between two blocks, for builds with an even width. Off: through the middle of a block.", false));
    private final NumberSetting length = add(new NumberSetting("Length", "How far the line goes in each direction.", 32, 8, 128, 8));

    private BlockPos center;
    private String dimension;

    Symmetry() {
        super(Category.TOOLS, "Symmetry line", "Puts a mirror line at the block you look at. The green box shows where your next block goes on the other side. It comes back at its last place in this world.");
    }

    static void register(de.kryptance.buildclient.module.ModuleManager modules) {
        Symmetry symmetry = new Symmetry();
        modules.add(symmetry);
        modules.add(new de.kryptance.buildclient.module.ActionModule(Category.TOOLS, "Move symmetry line", "Puts the symmetry line at the block you look at.",
                symmetry::moveHere)).visibleWhen(symmetry::isEnabled);
    }

    private void moveHere() {
        center = Look.block(128);
        dimension = WorldData.dimension();
        WorldData data = WorldData.get();
        if (data != null) {
            data.symmetry = new WorldData.SymmetryLine();
            data.symmetry.dimension = dimension;
            data.symmetry.x = center.getX();
            data.symmetry.y = center.getY();
            data.symmetry.z = center.getZ();
            data.save();
        }
        Feedback.show("Symmetry line set");
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (enabled) {
            WorldData data = WorldData.get();
            WorldData.SymmetryLine saved = data == null ? null : data.symmetry;
            BlockPos player = net.minecraft.client.Minecraft.getInstance().player.blockPosition();
            if (saved != null && saved.dimension.equals(WorldData.dimension())
                    && player.distSqr(new BlockPos(saved.x, saved.y, saved.z)) < 200 * 200) {
                center = new BlockPos(saved.x, saved.y, saved.z);
                dimension = saved.dimension;
                Feedback.show("Symmetry line is back at its last place. \"Move symmetry line\" moves it.");
            } else {
                moveHere();
            }
        }
    }

    /** The line belongs to one place, so it starts switched off. */
    @Override
    public boolean savesState() {
        return false;
    }

    @Override
    public void tick() {
        if (!isEnabled() || ReplayState.inReplay() || !WorldData.dimension().equals(dimension)) {
            return;
        }
        boolean turn = direction.get() == Direction.TURN;
        boolean alongZ = !turn && direction.get() != Direction.EAST_WEST;
        boolean alongX = !turn && direction.get() != Direction.NORTH_SOUTH;
        double offset = between.get() ? 1 : 0.5;
        double x = center.getX() + offset;
        double z = center.getZ() + offset;
        double y = center.getY() + 1.02;
        double n = length.get();
        BlockHitResult hit = Look.hit(64);
        try (var ignored = Minecraft.getInstance().collectPerTickGizmos()) {
            if (alongZ) {
                Gizmos.line(new Vec3(x, y, z - n), new Vec3(x, y, z + n), LINE, 3).setAlwaysOnTop();
            }
            if (alongX) {
                Gizmos.line(new Vec3(x - n, y, z), new Vec3(x + n, y, z), LINE, 3).setAlwaysOnTop();
            }
            Gizmos.line(new Vec3(x, y, z), new Vec3(x, y + 16, z), LINE, 3).setAlwaysOnTop();
            if (turn) {
                // A cross on the ground marks the middle that everything turns around.
                Gizmos.line(new Vec3(x - 2, y, z), new Vec3(x + 2, y, z), LINE, 3).setAlwaysOnTop();
                Gizmos.line(new Vec3(x, y, z - 2), new Vec3(x, y, z + 2), LINE, 3).setAlwaysOnTop();
            }
            if (hit != null && turn) {
                BlockPos next = hit.getBlockPos().relative(hit.getDirection());
                // Block centres relative to the middle, turned by 90, 180 and 270 degrees.
                double dx = next.getX() + 0.5 - x;
                double dz = next.getZ() + 0.5 - z;
                double[][] turns = {{-dz, dx}, {-dx, -dz}, {dz, -dx}};
                for (double[] t : turns) {
                    ghost(new BlockPos((int) Math.floor(x + t[0]), next.getY(), (int) Math.floor(z + t[1])), next);
                }
            } else if (hit != null) {
                BlockPos next = hit.getBlockPos().relative(hit.getDirection());
                BlockPos mirrorX = new BlockPos((int) Math.round(2 * x - 1) - next.getX(), next.getY(), next.getZ());
                BlockPos mirrorZ = new BlockPos(next.getX(), next.getY(), (int) Math.round(2 * z - 1) - next.getZ());
                if (alongZ) {
                    ghost(mirrorX, next);
                }
                if (alongX) {
                    ghost(mirrorZ, next);
                }
                if (alongX && alongZ) {
                    ghost(new BlockPos(mirrorX.getX(), next.getY(), mirrorZ.getZ()), next);
                }
            }
        }
    }

    private static void ghost(BlockPos pos, BlockPos own) {
        if (!pos.equals(own)) {
            Gizmos.cuboid(pos, 0.01f, GizmoStyle.strokeAndFill(GHOST, 3, 0x306BDB7B)).setAlwaysOnTop();
        }
    }
}
