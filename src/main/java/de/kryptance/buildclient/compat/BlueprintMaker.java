package de.kryptance.buildclient.compat;

import de.kryptance.buildclient.util.Feedback;
import fi.dy.masa.litematica.schematic.LitematicaSchematic;
import fi.dy.masa.litematica.schematic.container.LitematicaBlockStateContainer;
import fi.dy.masa.litematica.selection.AreaSelection;
import fi.dy.masa.litematica.selection.Box;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.nio.file.Path;

/** Turns generated blocks into a normal .litematic file and shows it in the world. */
public final class BlueprintMaker {

    @FunctionalInterface
    public interface Blocks {
        /** @return null for air */
        BlockState at(int x, int y, int z);
    }

    private static final String REGION = "main";

    private BlueprintMaker() {
    }

    /** @param centered true to put the middle of the bottom at the block you look at, false for the corner */
    public static void create(String name, int sizeX, int sizeY, int sizeZ, boolean centered, Blocks blocks) {
        AreaSelection area = new AreaSelection();
        area.setName(name);
        area.addSubRegionBox(new Box(BlockPos.ZERO, new BlockPos(sizeX - 1, sizeY - 1, sizeZ - 1), REGION), true);
        area.setExplicitOrigin(BlockPos.ZERO);
        LitematicaSchematic schematic = LitematicaSchematic.createEmptySchematic(area, Minecraft.getInstance().getUser().getName());
        LitematicaBlockStateContainer container = schematic == null ? null : schematic.getSubRegionContainer(REGION);
        if (container == null) {
            Feedback.show("Litematica could not create this blueprint");
            return;
        }
        int total = 0;
        for (int y = 0; y < sizeY; y++) {
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++) {
                    BlockState state = blocks.at(x, y, z);
                    if (state != null && !state.isAir()) {
                        container.set(x, y, z, state);
                        total++;
                    }
                }
            }
        }
        schematic.getMetadata().setName(name);
        schematic.getMetadata().setTotalBlocks(total);
        schematic.getMetadata().setTimeCreated(System.currentTimeMillis());
        schematic.getMetadata().setTimeModifiedToNow();

        Path folder = LitematicaBridge.folder().resolve("Build Client");
        String file = name.replaceAll("[^A-Za-z0-9 ._-]", "_");
        if (!schematic.writeToFile(folder, file, true)) {
            Feedback.show("The blueprint could not be saved");
            return;
        }
        LitematicaBridge.Blueprint blueprint = LitematicaBridge.read(folder.resolve(file + ".litematic"));
        if (blueprint == null) {
            Feedback.show("The blueprint could not be loaded");
            return;
        }
        BlockPos target = LitematicaBridge.target();
        LitematicaBridge.place(blueprint, centered ? target.offset(-sizeX / 2, 0, -sizeZ / 2) : target);
        Feedback.show(name + ": " + total + " blocks. Use the Blueprints panel to move or rotate it.");
    }
}
