package de.kryptance.buildclient.feature;

import net.minecraft.client.gui.GuiGraphics;

/** A module that draws over the whole screen, for example markers. */
public interface HudLayer {
    void render(GuiGraphics graphics);
}
