package de.kryptance.buildclient.gui;

import de.kryptance.buildclient.feature.Palette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Locale;

/** Pick two blocks and see a colour gradient between them. */
public final class GradientScreen extends ListScreen<Block> {

    private static Block start = Blocks.WHITE_CONCRETE;
    private static Block end = Blocks.BLACK_CONCRETE;
    /** Optional third colour in the middle, or null. */
    private static Block middle;
    private static int steps = 7;

    private final List<Block> all = Palette.gradientBlocks();
    private List<Block> shown = all;
    private String shownQuery = "";
    private List<Block> gradient;
    private Button setStart;
    private Button setEnd;
    private Button setMiddle;

    public GradientScreen(Screen parent) {
        super(parent, "Gradient maker", "Type a block name");
        if (Minecraft.getInstance().player.getMainHandItem().getItem() instanceof BlockItem item && all.contains(item.getBlock())) {
            start = item.getBlock();
        }
        update();
    }

    private void update() {
        if (middle == null) {
            gradient = Palette.gradient(start, end, steps);
            return;
        }
        // Two halves that share the middle block.
        int first = (steps + 1) / 2;
        List<Block> list = new java.util.ArrayList<>(Palette.gradient(start, middle, Math.max(2, first)));
        List<Block> second = Palette.gradient(middle, end, Math.max(2, steps - list.size() + 1));
        list.addAll(second.subList(1, second.size()));
        gradient = list;
    }

    @Override
    protected void addButtons() {
        setStart = button("Start", 40, () -> {
            start = selected;
            update();
        });
        setMiddle = button("Middle", 46, () -> {
            // The middle block again removes it.
            middle = selected == middle ? null : selected;
            update();
        });
        setEnd = button("End", 34, () -> {
            end = selected;
            update();
        });
        button("Shorter", 50, () -> {
            steps = Math.max(3, steps - 1);
            update();
        });
        button("Longer", 46, () -> {
            steps = Math.min(16, steps + 1);
            update();
        });
        clicked(selected);
    }

    @Override
    protected void clicked(Block block) {
        setStart.active = setEnd.active = setMiddle.active = selected != null;
    }

    @Override
    protected List<Block> items() {
        String query = query().toLowerCase(Locale.ROOT);
        if (!query.equals(shownQuery)) {
            shownQuery = query;
            shown = all.stream().filter(b -> b.getName().getString().toLowerCase(Locale.ROOT).contains(query)).toList();
        }
        return shown;
    }

    @Override
    protected Row row(Block block) {
        return new Row(new ItemStack(block), 0, block.getName().getString(), block == start ? "start" : block == end ? "end" : block == middle ? "middle" : "", false);
    }

    @Override
    protected String info() {
        return start.getName().getString() + (middle == null ? "" : " to " + middle.getName().getString())
                + " to " + end.getName().getString() + ", " + gradient.size() + " blocks. Point at an icon to see its name.";
    }

    @Override
    protected int footerHeight() {
        return 24;
    }

    @Override
    protected void renderFooter(GuiGraphics graphics, int x, int y, int mouseX, int mouseY) {
        for (Block block : gradient) {
            ItemStack stack = new ItemStack(block);
            graphics.renderItem(stack, x, y);
            if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) {
                graphics.setTooltipForNextFrame(font, stack.getHoverName(), mouseX, mouseY);
            }
            x += 20;
        }
    }
}
