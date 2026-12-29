package de.kryptance.buildclient.feature;

import com.mojang.blaze3d.platform.NativeImage;
import de.kryptance.buildclient.BuildClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.level.block.GlazedTerracottaBlock;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Finds full blocks with a similar average colour, using the textures of your resource pack. */
public final class Palette {

    public record Match(Block block, int percent) {
    }

    /** Average colour per block in the Lab colour space, where distance is close to what the eye sees. */
    private static Map<Block, double[]> colors;
    private static Object loadedFrom;
    private static final Map<Block, double[]> LINEAR = new HashMap<>();

    /** Which blocks a picture may use. */
    public enum Set {
        COLOURED("Coloured", "(wool|concrete|terracotta)$"), WOOL("Wool", "wool$"), CONCRETE("Concrete", "concrete$"),
        // Everything you can get in survival: no spawners, budding amethyst and so on.
        SURVIVAL("Survival blocks", "^(?!(spawner|trial_spawner|vault|budding_amethyst|reinforced_deepslate|suspicious_sand|suspicious_gravel"
                + "|frogspawn|chorus_plant|end_portal_frame|infested_.*|.*command_block|structure_block|jigsaw|test_block|test_instance_block)$)"),
        ALL("All blocks", "");

        private final String label;
        private final java.util.regex.Pattern pattern;
        private Map<Block, double[]> blocks;

        Set(String label, String regex) {
            this.label = label;
            this.pattern = java.util.regex.Pattern.compile(regex);
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private Palette() {
    }

    private static void reset() {
        colors = null;
        LINEAR.clear();
        for (Set set : Set.values()) {
            set.blocks = null;
        }
    }

    public static List<Match> similar(Block block) {
        load();
        double[] wanted = colors.containsKey(block) ? colors.get(block) : average(block);
        if (wanted == null) {
            return List.of();
        }
        return colors.entrySet().stream().filter(e -> e.getKey() != block)
                .map(e -> new Match(e.getKey(), (int) Math.max(0, Math.round(100 - distance(wanted, e.getValue())))))
                .sorted(Comparator.comparingInt(Match::percent).reversed()).limit(60).toList();
    }

    private static void load() {
        // The sprites are new objects after every reload of the resource packs.
        Object now = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(Blocks.STONE.defaultBlockState());
        if (now != loadedFrom) {
            reset();
            loadedFrom = now;
        }
        if (colors == null) {
            colors = new HashMap<>();
            for (Block candidate : BuiltInRegistries.BLOCK) {
                double[] color = isBuildingBlock(candidate) ? average(candidate) : null;
                if (color != null) {
                    colors.put(candidate, color);
                }
            }
        }
    }

    /** Plain blocks: not see-through, nothing that falls, stores items or has a strong pattern. */
    private static boolean isPlain(Block block) {
        BlockState state = block.defaultBlockState();
        return state.canOcclude() && !state.hasBlockEntity() && !(block instanceof FallingBlock)
                && !(block instanceof ShulkerBoxBlock) && !(block instanceof GlazedTerracottaBlock) && !(block instanceof LeavesBlock);
    }

    public static List<Block> gradientBlocks() {
        load();
        return colors.keySet().stream().filter(Palette::isPlain)
                .sorted(Comparator.comparing(b -> b.getName().getString())).toList();
    }

    /** Blocks whose colours lead evenly from the first to the last one. No block appears twice. */
    public static List<Block> gradient(Block from, Block to, int steps) {
        load();
        double[] a = colors.get(from);
        double[] b = colors.get(to);
        List<Block> result = new ArrayList<>();
        result.add(from);
        for (int i = 1; a != null && b != null && i < steps - 1; i++) {
            double t = (double) i / (steps - 1);
            double[] wanted = {a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
            colors.entrySet().stream().filter(e -> isPlain(e.getKey()) && e.getKey() != to && !result.contains(e.getKey()))
                    .min(Comparator.comparingDouble(e -> distance(wanted, e.getValue()))).ifPresent(e -> result.add(e.getKey()));
        }
        result.add(to);
        return result;
    }

    /** @param rgb linear red, green and blue from 0 to 1 */
    static Block nearest(double[] rgb, Set set) {
        load();
        if (set.blocks == null) {
            set.blocks = new HashMap<>();
            colors.forEach((block, color) -> {
                if (isPlain(block) && set.pattern.matcher(BuiltInRegistries.BLOCK.getKey(block).getPath()).find()) {
                    set.blocks.put(block, color);
                }
            });
        }
        double[] wanted = lab(rgb[0], rgb[1], rgb[2]);
        Block best = null;
        double bestDistance = Double.MAX_VALUE;
        for (var entry : set.blocks.entrySet()) {
            double distance = distance(wanted, entry.getValue());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = entry.getKey();
            }
        }
        return best;
    }

    static double[] linearColor(Block block) {
        return LINEAR.get(block);
    }

    private static boolean isBuildingBlock(Block block) {
        BlockState state = block.defaultBlockState();
        return block.asItem() != Items.AIR && !(block instanceof InfestedBlock) && !(block instanceof GameMasterBlock)
                && state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) >= 0
                && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    private static double distance(double[] a, double[] b) {
        return Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2));
    }

    private static double[] average(Block block) {
        Minecraft mc = Minecraft.getInstance();
        BlockState state = block.defaultBlockState();
        Identifier sprite = mc.getBlockRenderer().getBlockModelShaper().getParticleIcon(state).contents().name();
        var resource = mc.getResourceManager().getResource(sprite.withPath(path -> "textures/" + path + ".png"));
        if (resource.isEmpty()) {
            return null;
        }
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            double r = 0;
            double g = 0;
            double b = 0;
            int count = 0;
            for (int argb : image.getPixels()) {
                if (argb >>> 24 >= 128) {
                    r += linear(argb >> 16 & 255);
                    g += linear(argb >> 8 & 255);
                    b += linear(argb & 255);
                    count++;
                }
            }
            if (count == 0) {
                return null;
            }
            // Leaves are grey in the texture and coloured by the game.
            int tint = mc.getBlockColors().getColor(state, null, null, 0);
            boolean leaves = tint != -1 && sprite.getPath().contains("leaves");
            double[] rgb = {r / count * (leaves ? linear(tint >> 16 & 255) : 1),
                    g / count * (leaves ? linear(tint >> 8 & 255) : 1),
                    b / count * (leaves ? linear(tint & 255) : 1)};
            LINEAR.put(block, rgb);
            return lab(rgb[0], rgb[1], rgb[2]);
        } catch (Exception e) {
            BuildClient.LOGGER.warn("No colour for {}: {}", block, e.toString());
            return null;
        }
    }

    static double linear(int channel) {
        double c = channel / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double[] lab(double r, double g, double b) {
        double x = curve((0.4124 * r + 0.3576 * g + 0.1805 * b) / 0.9505);
        double y = curve(0.2126 * r + 0.7152 * g + 0.0722 * b);
        double z = curve((0.0193 * r + 0.1192 * g + 0.9505 * b) / 1.089);
        return new double[]{116 * y - 16, 500 * (x - y), 200 * (y - z)};
    }

    private static double curve(double t) {
        return t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16.0 / 116;
    }
}
