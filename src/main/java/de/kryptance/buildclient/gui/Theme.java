package de.kryptance.buildclient.gui;

import net.minecraft.client.gui.Font;

final class Theme {

    static final int BACKGROUND = 0xD8121418;
    static final int HEADER = 0xF01B2230;
    static final int ACCENT = 0xFF4C8DFF;
    static final int ROW_ON = 0xC0243A5E;
    static final int ROW_HOVER = 0x40FFFFFF;
    static final int SETTING = 0x60000000;
    static final int TEXT = 0xFFE8ECF2;
    static final int DIM = 0xFF98A1B0;
    static final int ERROR = 0xFFFF6B6B;
    static final int TRACK = 0xFF39445A;

    private Theme() {
    }

    static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width(".."))) + "..";
    }
}
