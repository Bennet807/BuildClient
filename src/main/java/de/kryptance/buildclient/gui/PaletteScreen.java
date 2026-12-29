package de.kryptance.buildclient.gui;

import de.kryptance.buildclient.feature.Palette;
import de.kryptance.buildclient.util.Feedback;
import de.kryptance.buildclient.util.Look;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.List;

public final class PaletteScreen extends ListScreen<Palette.Match> {

    private Block block;
    private List<Palette.Match> matches;

    private PaletteScreen(Screen parent, Block block) {
        super(parent, "Matching blocks", null);
        show(block);
    }

    public static void open(Screen parent) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player.getMainHandItem().getItem() instanceof BlockItem item) {
            mc.setScreen(new PaletteScreen(parent, item.getBlock()));
        } else if (Look.hit(64) != null) {
            mc.setScreen(new PaletteScreen(parent, mc.level.getBlockState(Look.block(64)).getBlock()));
        } else {
            Feedback.show("Hold a block or look at one");
        }
    }

    private void show(Block block) {
        this.block = block;
        matches = Palette.similar(block);
    }

    @Override
    protected void addButtons() {
        button("Add to project", 84, () -> de.kryptance.buildclient.feature.Projects.addToPalette(block));
    }

    @Override
    protected List<Palette.Match> items() {
        return matches;
    }

    @Override
    protected Row row(Palette.Match match) {
        return new Row(new ItemStack(match.block()), 0, match.block().getName().getString(), match.percent() + "% alike", false);
    }

    @Override
    protected void clicked(Palette.Match match) {
        show(match.block());
    }

    @Override
    protected String info() {
        if (!Feedback.current().isEmpty()) {
            return Feedback.current();
        }
        return "Similar to " + block.getName().getString() + ". Click a block to continue from there.";
    }
}
