package de.kryptance.buildclient.feature;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;

/** A coloured dot with a label at a place in the world. Places outside the view stick to the edge. */
final class Marker {

    private Marker() {
    }

    static void draw(GuiGraphics graphics, Vec3 pos, String label, int color) {
        draw(graphics, pos, label, color, -1);
    }

    /** @param slot row at the screen side for a place behind you, or -1 to hide it */
    static void draw(GuiGraphics graphics, Vec3 pos, String label, int color, int slot) {
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 direction = pos.subtract(camera.position());
        if (direction.dot(new Vec3(camera.forwardVector())) <= 0.05) {
            if (slot >= 0) {
                boolean left = direction.dot(new Vec3(camera.leftVector())) > 0;
                String text = left ? "< " + label : label + " >";
                int w = mc.font.width(text);
                int x = left ? 4 : graphics.guiWidth() - w - 4;
                int y = graphics.guiHeight() / 2 + 20 + slot * 13;
                graphics.fill(x - 2, y - 2, x + w + 2, y + 9, 0x90000000);
                graphics.fill(left ? x - 2 : x + w + 1, y - 2, left ? x - 1 : x + w + 2, y + 9, color);
                graphics.drawString(mc.font, text, x, y, 0xFFFFFFFF);
            }
            return;
        }
        Vec3 screen = mc.gameRenderer.projectPointToScreen(pos);
        int x = (int) Math.clamp((screen.x + 1) / 2 * graphics.guiWidth(), 8, graphics.guiWidth() - 8);
        int y = (int) Math.clamp((1 - screen.y) / 2 * graphics.guiHeight(), 8, graphics.guiHeight() - 20);
        Font font = mc.font;
        int w = font.width(label);
        int left = Math.clamp(x - w / 2, 3, Math.max(3, graphics.guiWidth() - w - 3));
        graphics.fill(x - 4, y - 4, x + 4, y + 4, 0xC0000000);
        graphics.fill(x - 3, y - 3, x + 3, y + 3, color);
        graphics.fill(left - 2, y + 6, left + w + 2, y + 17, 0x90000000);
        graphics.drawString(font, label, left, y + 8, 0xFFFFFFFF);
    }
}
