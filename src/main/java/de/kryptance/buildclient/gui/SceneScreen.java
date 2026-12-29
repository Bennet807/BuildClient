package de.kryptance.buildclient.gui;

import de.kryptance.buildclient.obs.Obs;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class SceneScreen extends ListScreen<String> {

    public SceneScreen(Screen parent) {
        super(parent, "OBS scenes", null);
    }

    @Override
    protected void addButtons() {
    }

    @Override
    protected List<String> items() {
        return Obs.scenes();
    }

    @Override
    protected Row row(String scene) {
        return new Row(ItemStack.EMPTY, 0, scene, scene.equals(Obs.scene()) ? "active" : "", false);
    }

    @Override
    protected void clicked(String scene) {
        Obs.switchScene(scene);
    }

    @Override
    protected String info() {
        return "Click a scene to switch to it.";
    }
}
