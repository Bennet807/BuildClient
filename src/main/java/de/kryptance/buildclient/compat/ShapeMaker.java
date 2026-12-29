package de.kryptance.buildclient.compat;

import de.kryptance.buildclient.module.ActionModule;
import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.ModuleManager;
import de.kryptance.buildclient.setting.BooleanSetting;
import de.kryptance.buildclient.setting.EnumSetting;
import de.kryptance.buildclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Makes shapes as blueprints, out of the block in your hand. */
final class ShapeMaker {

    enum Shape {
        DOME("dome"), SPHERE("sphere"), TOWER("round tower"), CONE("cone roof"), PYRAMID("pyramid"),
        ARCH("arch"), ROOF("gable roof"), SPIRAL("spiral stairs");

        private final String label;

        Shape(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    enum Part {
        WHOLE("whole"), HALF("half"), QUARTER("quarter");

        private final String label;

        Part(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** True for every position that belongs to the solid body, measured from the bottom centre. */
    @FunctionalInterface
    interface Body {
        boolean contains(int x, int y, int z);
    }

    private ShapeMaker() {
    }

    static void register(ModuleManager modules) {
        EnumSetting<Shape> shape = new EnumSetting<>("Shape", "Click to change it.", Shape.DOME);
        NumberSetting radius = new NumberSetting("Radius", "From the middle to the edge. The shape is twice this plus one block wide.", 8, 2, 64, 1);
        NumberSetting height = new NumberSetting("Height", "Height in blocks.", 10, 2, 128, 1);
        NumberSetting length = new NumberSetting("Length", "Length in blocks.", 12, 1, 128, 1);
        BooleanSetting filled = new BooleanSetting("Filled", "Fills the inside too.", false);
        EnumSetting<Part> part = new EnumSetting<>("Part", "Half or a quarter, for example a half dome against a wall. The cut side stays open.", Part.WHOLE);
        ActionModule make = modules.add(new ActionModule(Category.BLUEPRINT, "Make a shape",
                "Makes a dome, arch, roof and more as a blueprint, out of the block in your hand. Right click to choose the shape.",
                () -> make(shape.get(), radius.getInt(), height.getInt(), length.getInt(), filled.get(), part.get())));
        make.add(shape);
        make.add(radius);
        make.add(height);
        make.add(length);
        make.add(filled);
        make.add(part);
        part.visibleWhen(() -> switch (shape.get()) {
            case DOME, SPHERE, TOWER, CONE, PYRAMID -> true;
            default -> false;
        });
        height.visibleWhen(() -> switch (shape.get()) {
            case TOWER, CONE, ARCH, SPIRAL -> true;
            default -> false;
        });
        length.visibleWhen(() -> shape.get() == Shape.ARCH || shape.get() == Shape.ROOF);
        filled.visibleWhen(() -> shape.get() != Shape.SPIRAL);
    }

    private static BlockState heldBlock() {
        if (Minecraft.getInstance().player.getMainHandItem().getItem() instanceof BlockItem item) {
            return item.getBlock().defaultBlockState();
        }
        return Blocks.STONE.defaultBlockState();
    }

    static void make(Shape shape, int r, int height, int length, boolean filled) {
        make(shape, r, height, length, filled, Part.WHOLE);
    }

    static void make(Shape shape, int r, int height, int length, boolean filled, Part part) {
        BlockState state = heldBlock();
        Block block = state.getBlock();
        boolean tunnel = shape == Shape.ARCH || shape == Shape.ROOF;
        int sizeY = switch (shape) {
            case DOME, PYRAMID, ROOF -> r + 1;
            case SPHERE -> 2 * r + 1;
            default -> height;
        };
        int sizeZ = tunnel ? length : 2 * r + 1;
        Body body = body(shape, r, height);
        boolean tunnelShape = tunnel || shape == Shape.SPIRAL;
        Part cut = tunnelShape ? Part.WHOLE : part;
        // The cut keeps the side towards +z (half) or +x and +z (quarter). Surfaces come from the whole body, so the cut stays open.
        Body kept = (x, y, z) -> body.contains(x, y, z) && (cut == Part.WHOLE || z >= 0 && (cut == Part.HALF || x >= 0));
        String name = (cut == Part.WHOLE ? "" : cut + " ") + shape + " r" + r + " h" + sizeY + (tunnel ? " l" + length : "") + " " + block.getName().getString();
        BlueprintMaker.create(name, 2 * r + 1, sizeY, sizeZ, true, (px, y, pz) -> {
            int x = px - r;
            int z = tunnel ? 0 : pz - r;
            if (!kept.contains(x, y, z) || !filled && shape != Shape.SPIRAL && !surface(body, shape, x, y, z, sizeY)) {
                return null;
            }
            if (shape == Shape.ROOF && block instanceof StairBlock) {
                return state.setValue(StairBlock.FACING, x <= 0 ? Direction.EAST : Direction.WEST);
            }
            return state;
        });
    }

    private static boolean surface(Body body, Shape shape, int x, int y, int z, int sizeY) {
        boolean side = !body.contains(x - 1, y, z) || !body.contains(x + 1, y, z)
                || !body.contains(x, y, z - 1) || !body.contains(x, y, z + 1);
        if (shape == Shape.TOWER) {
            return side;
        }
        // Open at the bottom, except for the sphere.
        boolean below = shape == Shape.SPHERE && !body.contains(x, y - 1, z);
        return side || below || y + 1 >= sizeY || !body.contains(x, y + 1, z);
    }

    static Body body(Shape shape, int r, int height) {
        double edge = (r + 0.5) * (r + 0.5);
        return switch (shape) {
            case DOME -> (x, y, z) -> x * x + y * y + z * z < edge;
            case SPHERE -> (x, y, z) -> x * x + (y - r) * (y - r) + z * z < edge;
            case TOWER -> (x, y, z) -> x * x + z * z < edge;
            case CONE -> (x, y, z) -> {
                double here = (r + 0.5) * (1 - (double) y / height);
                return y < height && x * x + z * z < here * here;
            };
            case PYRAMID -> (x, y, z) -> Math.max(Math.abs(x), Math.abs(z)) <= r - y;
            // z plays no role here: every slice along the length is the same.
            case ARCH -> (x, y, z) -> Math.pow(x / (r + 0.5), 2) + Math.pow(y / (height - 0.5), 2) < 1;
            case ROOF -> (x, y, z) -> Math.abs(x) <= r - y;
            case SPIRAL -> (x, y, z) -> {
                if (x == 0 && z == 0) {
                    return true;
                }
                if (x * x + z * z >= edge) {
                    return false;
                }
                // One step per block of height. Wide stairs need more steps per turn.
                int steps = Math.max(8, (int) Math.round(Math.PI * r));
                double angle = (Math.atan2(z, x) / (2 * Math.PI) + 1) % 1;
                double from = (double) Math.floorMod(y, steps) / steps;
                // Slightly wider than one step, so the inner blocks have no gaps.
                return (angle - from + 1) % 1 < 1.35 / steps;
            };
        };
    }
}
