package de.kryptance.buildclient.gui;

import de.kryptance.buildclient.BuildClient;
import de.kryptance.buildclient.compat.LitematicaBridge;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Path;
import java.util.List;

/** Simple list of blueprint files: click one, see its size, place it. */
public final class BlueprintScreen extends ListScreen<Path> {

    private final List<Path> files = LitematicaBridge.files();
    private LitematicaBridge.Blueprint blueprint;
    private String info = files.isEmpty() ? "No .litematic files in the schematics folder yet." : "Click a blueprint to see its size.";
    private Button place;

    public BlueprintScreen(Screen parent) {
        super(parent, "Load blueprint", null);
    }

    @Override
    protected void addButtons() {
        place = button("Place where I look", 130, () -> {
            LitematicaBridge.place(blueprint);
            minecraft.setScreen(null);
        });
        place.active = blueprint != null;
        button("Open folder", 80, () -> Util.getPlatform().openPath(LitematicaBridge.folder()));
    }

    @Override
    protected List<Path> items() {
        return files;
    }

    @Override
    protected Row row(Path file) {
        String name = LitematicaBridge.folder().relativize(file).toString().replaceAll("\\.litematic$", "");
        return new Row(ItemStack.EMPTY, 0, name, "", false);
    }

    @Override
    protected void clicked(Path file) {
        try {
            blueprint = LitematicaBridge.read(file);
        } catch (Exception | LinkageError e) {
            BuildClient.LOGGER.error("Could not read {}", file, e);
            blueprint = null;
        }
        info = blueprint == null ? "This file could not be read." : blueprint.details;
        place.active = blueprint != null;
    }

    @Override
    protected String info() {
        return info;
    }
}
