package de.kryptance.buildclient.hud;

import de.kryptance.buildclient.module.Category;
import de.kryptance.buildclient.module.ToggleModule;
import de.kryptance.buildclient.setting.ColorSetting;
import de.kryptance.buildclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** A movable block of text lines on the HUD. Subclasses only deliver the lines. */
public abstract class HudModule extends ToggleModule {

    /** @param icon item drawn in front of the text, or EMPTY; @param color 0 = the colour setting */
    public record Line(ItemStack icon, String text, int color) {
        public static Line of(String text) {
            return new Line(ItemStack.EMPTY, text, 0);
        }
    }

    public record Box(int x, int y, int width, int height) {
        public boolean contains(double mx, double my) {
            return mx >= x && mx < x + width && my >= y && my < y + height;
        }
    }

    private static final int TEXT_LINE = 10;
    private static final int ICON_LINE = 17;

    // Share of the free space left/above the block, so it keeps its place at any window size.
    private final NumberSetting posX;
    private final NumberSetting posY;
    private final ColorSetting color;

    protected HudModule(String name, String description, double x, double y) {
        super(Category.HUD, name, description);
        posX = add(new NumberSetting("x", "", x, 0, 1, 0.0001));
        posY = add(new NumberSetting("y", "", y, 0, 1, 0.0001));
        posX.visibleWhen(() -> false);
        posY.visibleWhen(() -> false);
        color = add(new ColorSetting("Colour", "Text colour. Click to change it.", 0xFFE8ECF2));
    }

    protected abstract List<Line> lines(Minecraft mc);

    /** Shown in the editor when there is nothing to display right now. */
    private List<Line> linesOrName(boolean editing) {
        Minecraft mc = Minecraft.getInstance();
        List<Line> lines = mc.player == null ? List.of() : lines(mc);
        return lines.isEmpty() && editing ? List.of(Line.of(name)) : lines;
    }

    public Box box(int screenW, int screenH, boolean editing) {
        Font font = Minecraft.getInstance().font;
        int w = 0;
        int h = 0;
        for (Line line : linesOrName(editing)) {
            boolean icon = !line.icon.isEmpty();
            w = Math.max(w, font.width(line.text) + (icon ? 19 : 0));
            h += icon ? ICON_LINE : TEXT_LINE;
        }
        return new Box(4 + (int) (posX.get() * Math.max(0, screenW - w - 8)),
                4 + (int) (posY.get() * Math.max(0, screenH - h - 8)), w, h);
    }

    public void moveTo(double x, double y, int screenW, int screenH) {
        Box box = box(screenW, screenH, true);
        posX.set((x - 4) / Math.max(1, screenW - box.width - 8));
        posY.set((y - 4) / Math.max(1, screenH - box.height - 8));
    }

    public void draw(GuiGraphics graphics, Box box, boolean editing) {
        Font font = Minecraft.getInstance().font;
        int y = box.y;
        if (box.height > 0) {
            graphics.fill(box.x - 3, box.y - 3, box.x + box.width + 3, box.y + box.height + 2, 0x60101319);
        }
        for (Line line : linesOrName(editing)) {
            int argb = line.color == 0 ? color.argb() : line.color;
            if (line.icon.isEmpty()) {
                graphics.drawString(font, line.text, box.x, y, argb);
                y += TEXT_LINE;
            } else {
                graphics.renderItem(line.icon, box.x, y);
                graphics.drawString(font, line.text, box.x + 19, y + 4, argb);
                y += ICON_LINE;
            }
        }
    }
}
