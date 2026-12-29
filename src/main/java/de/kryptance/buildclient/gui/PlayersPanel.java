package de.kryptance.buildclient.gui;

import de.kryptance.buildclient.mixin.PlayerTabOverlayAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Content of the player list panel: same names, order, header and footer as the vanilla Tab list. */
final class PlayersPanel {

    static final int WIDTH = 170;
    private static final int ROW = 11;
    private static final int LINE = 9;

    private final Minecraft mc = Minecraft.getInstance();
    private final Font font = mc.font;

    private List<PlayerInfo> players = List.of();
    private List<FormattedCharSequence> header = List.of();
    private List<FormattedCharSequence> footer = List.of();

    /** Call once per frame before the other methods. */
    void refresh() {
        PlayerTabOverlayAccessor tab = (PlayerTabOverlayAccessor) mc.gui.getTabList();
        players = mc.player == null ? List.of() : tab.buildclient$players();
        header = split(tab.buildclient$header());
        footer = split(tab.buildclient$footer());
    }

    private List<FormattedCharSequence> split(Component text) {
        return text == null || text.getString().isBlank() ? List.of() : font.split(text, WIDTH - 8);
    }

    String title() {
        int online = mc.getConnection() == null ? 0 : mc.getConnection().getListedOnlinePlayers().size();
        return "Players (" + online + ")";
    }

    int height() {
        int gaps = (header.isEmpty() ? 0 : 4) + (footer.isEmpty() ? 0 : 4);
        return (header.size() + footer.size()) * LINE + gaps + players.size() * ROW + 2;
    }

    void render(GuiGraphics graphics, int x, int y) {
        PlayerTabOverlay tab = mc.gui.getTabList();
        y = centered(graphics, header, x, y + 1);
        for (PlayerInfo info : players) {
            PlayerFaceRenderer.draw(graphics, info.getSkin(), x + 4, y + 1, 8);
            String ping = info.getLatency() + " ms";
            int pingWidth = font.width(ping);
            int right = x + WIDTH - 4;
            graphics.drawString(font, ping, right - pingWidth, y + 1, pingColor(info.getLatency()));
            graphics.enableScissor(x + 15, y, right - pingWidth - 3, y + ROW);
            graphics.drawString(font, tab.getNameForDisplay(info), x + 15, y + 1, 0xFFFFFFFF);
            graphics.disableScissor();
            y += ROW;
        }
        if (!footer.isEmpty()) {
            centered(graphics, footer, x, y + 4);
        }
    }

    private int centered(GuiGraphics graphics, List<FormattedCharSequence> lines, int x, int y) {
        if (lines.isEmpty()) {
            return y;
        }
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, x + (WIDTH - font.width(line)) / 2, y, 0xFFFFFFFF);
            y += LINE;
        }
        return y + 4;
    }

    private static int pingColor(int ping) {
        return ping < 100 ? 0xFF6BDB7B : ping < 250 ? 0xFFFFD24C : Theme.ERROR;
    }
}
