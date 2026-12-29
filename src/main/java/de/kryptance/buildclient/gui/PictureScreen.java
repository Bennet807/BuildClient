package de.kryptance.buildclient.gui;

import de.kryptance.buildclient.BuildClient;
import de.kryptance.buildclient.compat.BlueprintMaker;
import de.kryptance.buildclient.feature.Palette;
import de.kryptance.buildclient.feature.Pictures;
import de.kryptance.buildclient.util.Feedback;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** Pick a picture and turn it into a blueprint. */
public final class PictureScreen extends ListScreen<Path> {

    private static final int[] WIDTHS = {16, 32, 48, 64, 96, 128, 192, 256};

    // Kept while the game runs, so you can try different options on the same picture.
    private static int widthIndex = 3;
    private static Palette.Set set = Palette.Set.COLOURED;
    private static boolean floor;
    private static boolean dither = true;

    private List<Path> files = Pictures.files();
    private Button make;

    public PictureScreen(Screen parent) {
        super(parent, "Picture to blueprint", null);
    }

    @Override
    protected void addButtons() {
        make = button("Make", 40, this::make);
        make.active = selected != null;
        option(() -> WIDTHS[widthIndex] + " wide", 56, () -> widthIndex = (widthIndex + 1) % WIDTHS.length);
        option(() -> set.toString(), 72, () -> set = Palette.Set.values()[(set.ordinal() + 1) % Palette.Set.values().length]);
        option(() -> floor ? "Floor" : "Wall", 36, () -> floor = !floor);
        option(() -> dither ? "Mixed" : "Plain", 38, () -> dither = !dither);
        button("Folder", 40, () -> Util.getPlatform().openPath(Pictures.folder()));
    }

    private void option(java.util.function.Supplier<String> label, int width, Runnable change) {
        Button[] self = new Button[1];
        self[0] = button(label.get(), width, () -> {
            change.run();
            self[0].setMessage(Component.literal(label.get()));
        });
    }

    private void make() {
        try {
            Block[][] blocks = Pictures.toBlocks(selected, WIDTHS[widthIndex], set, dither);
            if (blocks == null) {
                Feedback.show("This file is not a picture");
                return;
            }
            int width = blocks[0].length;
            int height = blocks.length;
            String name = selected.getFileName().toString().replaceAll("\\.[^.]*$", "") + " " + width + "x" + height;
            minecraft.setScreen(null);
            // Turn it so that it is the right way round for the player, whatever direction they look in.
            Direction facing = minecraft.player.getDirection();
            boolean alongZ = facing.getAxis() == Direction.Axis.X;
            boolean flip = facing == Direction.SOUTH || facing == Direction.WEST;
            int depth = floor ? height : 1;
            BlueprintMaker.create(name, alongZ ? depth : width, floor ? 1 : height, alongZ ? width : depth, true, (x, y, z) -> {
                int right = alongZ ? z : x;
                int column = flip ? width - 1 - right : right;
                if (!floor) {
                    return state(blocks[height - 1 - y][column]);
                }
                int away = alongZ ? x : z;
                // The top of the picture points away from the player.
                return state(blocks[facing == Direction.SOUTH || facing == Direction.EAST ? height - 1 - away : away][column]);
            });
        } catch (IOException e) {
            BuildClient.LOGGER.error("Could not read {}", selected, e);
            Feedback.show("This picture could not be read");
        }
    }

    private static net.minecraft.world.level.block.state.BlockState state(Block block) {
        return block == null ? null : block.defaultBlockState();
    }

    @Override
    public void onFilesDrop(List<Path> dropped) {
        for (Path file : dropped) {
            if (!Pictures.isPicture(file)) {
                continue;
            }
            try {
                Path copy = Pictures.folder().resolve(file.getFileName().toString());
                Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
                selected = copy;
                make.active = true;
            } catch (IOException e) {
                BuildClient.LOGGER.error("Could not copy {}", file, e);
            }
        }
        files = Pictures.files();
    }

    @Override
    protected List<Path> items() {
        return files;
    }

    @Override
    protected Row row(Path file) {
        return new Row(ItemStack.EMPTY, 0, file.getFileName().toString(), "", false);
    }

    @Override
    protected void clicked(Path file) {
        make.active = true;
    }

    @Override
    protected String info() {
        return files.isEmpty() ? "Drag a picture from Windows onto this window." : "Mixed blends colours from a distance. You can drag in more pictures.";
    }
}
