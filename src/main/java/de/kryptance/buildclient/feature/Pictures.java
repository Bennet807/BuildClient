package de.kryptance.buildclient.feature;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Block;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Turns a picture into blocks with matching colours. */
public final class Pictures {

    private Pictures() {
    }

    public static Path folder() {
        Path folder = Minecraft.getInstance().gameDirectory.toPath().resolve("buildclient-pictures");
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            de.kryptance.buildclient.BuildClient.LOGGER.error("Could not create {}", folder, e);
        }
        return folder;
    }

    public static boolean isPicture(Path file) {
        return file.getFileName().toString().toLowerCase(Locale.ROOT).matches(".*\\.(png|jpe?g|gif|bmp)");
    }

    public static List<Path> files() {
        try (Stream<Path> files = Files.list(folder())) {
            return files.filter(Pictures::isPicture).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** @return [row][column], null for transparent places, or null if the file is not a picture */
    public static Block[][] toBlocks(Path file, int width, Palette.Set set, boolean dither) throws IOException {
        BufferedImage image = ImageIO.read(file.toFile());
        if (image == null) {
            return null;
        }
        int height = Math.clamp(Math.round((float) image.getHeight() * width / image.getWidth()), 1, 320);
        double[][][] pixels = new double[height][width][];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                pixels[y][x] = average(image, x, y, width, height);
            }
        }
        Block[][] blocks = new Block[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double[] wanted = pixels[y][x];
                if (wanted == null) {
                    continue;
                }
                for (int c = 0; c < 3; c++) {
                    wanted[c] = Math.clamp(wanted[c], 0, 1);
                }
                Block block = Palette.nearest(wanted, set);
                blocks[y][x] = block;
                if (dither) {
                    // Floyd-Steinberg: hand the colour error on to the neighbours.
                    double[] got = Palette.linearColor(block);
                    spread(pixels, x + 1, y, wanted, got, 7 / 16.0);
                    spread(pixels, x - 1, y + 1, wanted, got, 3 / 16.0);
                    spread(pixels, x, y + 1, wanted, got, 5 / 16.0);
                    spread(pixels, x + 1, y + 1, wanted, got, 1 / 16.0);
                }
            }
        }
        return blocks;
    }

    private static void spread(double[][][] pixels, int x, int y, double[] wanted, double[] got, double share) {
        if (y < pixels.length && x >= 0 && x < pixels[y].length && pixels[y][x] != null) {
            for (int c = 0; c < 3; c++) {
                pixels[y][x][c] += (wanted[c] - got[c]) * share;
            }
        }
    }

    private static double[] average(BufferedImage image, int x, int y, int width, int height) {
        int x0 = x * image.getWidth() / width;
        int x1 = Math.max(x0 + 1, (x + 1) * image.getWidth() / width);
        int y0 = y * image.getHeight() / height;
        int y1 = Math.max(y0 + 1, (y + 1) * image.getHeight() / height);
        double[] sum = new double[3];
        int visible = 0;
        for (int py = y0; py < Math.min(y1, image.getHeight()); py++) {
            for (int px = x0; px < Math.min(x1, image.getWidth()); px++) {
                int argb = image.getRGB(px, py);
                if (argb >>> 24 >= 128) {
                    sum[0] += Palette.linear(argb >> 16 & 255);
                    sum[1] += Palette.linear(argb >> 8 & 255);
                    sum[2] += Palette.linear(argb & 255);
                    visible++;
                }
            }
        }
        if (visible * 2 < (x1 - x0) * (y1 - y0)) {
            return null;
        }
        for (int c = 0; c < 3; c++) {
            sum[c] /= visible;
        }
        return sum;
    }
}
