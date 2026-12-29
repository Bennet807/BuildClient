package de.kryptance.buildclient.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** A scrolling list with an optional text box on top and buttons below. */
abstract class ListScreen<T> extends Screen {

    /** @param swatch colour square in front of the text, 0 for none */
    protected record Row(ItemStack icon, int swatch, String text, String right, boolean dim) {
    }

    private static final int ROW = 18;
    private static final int W = 330;

    private final Screen parent;
    private final String heading;
    /** Grey text in the empty text box, or null for no text box. */
    private final String boxHint;
    protected EditBox box;
    protected T selected;
    private int scroll;
    private int buttonX;

    protected ListScreen(Screen parent, String heading, String boxHint) {
        super(Component.literal(heading));
        this.parent = parent;
        this.heading = heading;
        this.boxHint = boxHint;
    }

    protected abstract List<T> items();

    protected abstract Row row(T item);

    /** Left click on a row. The row is already selected. */
    protected void clicked(T item) {
    }

    /** One line below the list. */
    protected abstract String info();

    protected abstract void addButtons();

    /** Extra space between the list and the buttons. */
    protected int footerHeight() {
        return 0;
    }

    protected void renderFooter(GuiGraphics graphics, int x, int y, int mouseX, int mouseY) {
    }

    protected final Button button(String label, int width, Runnable action) {
        Button button = addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(buttonX, height - 40, width, 20).build());
        buttonX += width + 4;
        return button;
    }

    protected final String query() {
        return box == null ? "" : box.getValue().trim();
    }

    private int left() {
        return (width - W) / 2;
    }

    private int listTop() {
        return boxHint == null ? 36 : 58;
    }

    private int listBottom() {
        return height - 60 - footerHeight();
    }

    @Override
    protected void init() {
        if (boxHint != null) {
            String old = query();
            box = new EditBox(font, left(), 36, W, 16, Component.literal(boxHint));
            box.setHint(Component.literal(boxHint).withColor(0x98A1B0));
            box.setMaxLength(60);
            box.setValue(old);
            box.setResponder(text -> scroll = 0);
            addRenderableWidget(box);
            setInitialFocus(box);
        }
        buttonX = left();
        addButtons();
        button("Back", 44, this::onClose);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0x50000000);
        graphics.fill(left() - 8, 16, left() + W + 8, height - 12, Theme.BACKGROUND);
        graphics.fill(left() - 8, 16, left() + W + 8, 32, Theme.HEADER);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawString(font, heading, left(), 20, Theme.TEXT);
        if (box != null && box.isFocused() && box.getValue().isEmpty()) {
            // The game only shows the hint while the box is not active.
            graphics.drawString(font, boxHint, left() + 8, 40, Theme.DIM);
        }
        List<T> items = items();
        int shown = listBottom() - listTop();
        int total = items.size() * ROW;
        scroll = Math.clamp(scroll, 0, Math.max(0, total - shown));
        T hovered = itemAt(items, mouseX, mouseY);
        graphics.enableScissor(left(), listTop(), left() + W, listBottom());
        for (int i = scroll / ROW; i < items.size() && i * ROW - scroll < shown; i++) {
            T item = items.get(i);
            int y = listTop() + i * ROW - scroll;
            if (item.equals(selected)) {
                graphics.fill(left(), y, left() + W, y + ROW, Theme.ROW_ON);
            } else if (item == hovered) {
                graphics.fill(left(), y, left() + W, y + ROW, Theme.ROW_HOVER);
            }
            Row row = row(item);
            int x = left() + 4;
            if (row.swatch != 0) {
                graphics.fill(x, y + 4, x + 10, y + 14, row.swatch);
                x += 15;
            }
            if (!row.icon.isEmpty()) {
                graphics.renderItem(row.icon, x, y + 1);
                x += 20;
            }
            int rightWidth = font.width(row.right);
            int rightX = left() + W - 6 - rightWidth;
            graphics.drawString(font, Theme.fit(font, row.text, rightX - x - 6), x, y + 5, row.dim ? Theme.DIM : Theme.TEXT);
            graphics.drawString(font, row.right, rightX, y + 5, Theme.DIM);
        }
        graphics.disableScissor();
        if (total > shown) {
            int bar = Math.max(8, shown * shown / total);
            int barY = listTop() + (shown - bar) * scroll / (total - shown);
            graphics.fill(left() + W + 2, barY, left() + W + 4, barY + bar, Theme.DIM);
        }
        graphics.drawString(font, Theme.fit(font, info(), W), left(), listBottom() + 6, Theme.DIM);
        renderFooter(graphics, left(), listBottom() + 19, mouseX, mouseY);
    }

    private T itemAt(List<T> items, double mx, double my) {
        if (mx < left() || mx >= left() + W || my < listTop() || my >= listBottom()) {
            return null;
        }
        int index = (int) (my - listTop() + scroll) / ROW;
        return index < items.size() ? items.get(index) : null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        T item = itemAt(items(), event.x(), event.y());
        boolean handled = true;
        if (item == null) {
            handled = super.mouseClicked(event, doubleClick);
        } else {
            selected = item;
            clicked(item);
        }
        // Buttons take the focus when clicked. Give it back, so you can always just type.
        if (box != null) {
            setFocused(box);
        }
        return handled;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll -= (int) (sy * ROW * 2);
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
