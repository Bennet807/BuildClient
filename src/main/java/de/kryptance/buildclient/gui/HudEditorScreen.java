package de.kryptance.buildclient.gui;

import de.kryptance.buildclient.BuildClient;
import de.kryptance.buildclient.hud.HudModule;
import de.kryptance.buildclient.module.Module;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag the HUD parts to where you want them. */
public final class HudEditorScreen extends Screen {

    private final Screen parent;
    private HudModule dragged;
    private double dragX;
    private double dragY;

    public HudEditorScreen(Screen parent) {
        super(Component.literal("Move HUD"));
        this.parent = parent;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0x60000000);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        for (Module module : BuildClient.modules().all()) {
            if (module instanceof HudModule hud && BuildClient.modules().isOn(hud)) {
                HudModule.Box box = hud.box(width, height, true);
                graphics.renderOutline(box.x() - 2, box.y() - 2, box.width() + 4, box.height() + 4,
                        hud == dragged || box.contains(mouseX, mouseY) ? Theme.ACCENT : Theme.DIM);
                hud.draw(graphics, box, true);
            }
        }
        graphics.drawCenteredString(font, "Drag the boxes. Press Esc when you are done.", width / 2, 8, Theme.TEXT);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (Module module : BuildClient.modules().all()) {
            if (module instanceof HudModule hud && hud.isEnabled()) {
                HudModule.Box box = hud.box(width, height, true);
                if (box.contains(event.x(), event.y())) {
                    dragged = hud;
                    dragX = event.x() - box.x();
                    dragY = event.y() - box.y();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragged == null) {
            return super.mouseDragged(event, dx, dy);
        }
        dragged.moveTo((event.x() - dragX), (event.y() - dragY), width, height);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragged = null;
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        BuildClient.config().save();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
