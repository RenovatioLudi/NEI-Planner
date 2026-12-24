package com.gtnhplanner.compat.mc;

import java.util.ArrayList;
import java.util.List;

import com.gtnhplanner.compat.gl.Gfx;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FormattedText;

/** 1.7.10's font renderer over the modern font; drawing goes through {@link Gfx}. */
public final class FontRenderer {

    static final FontRenderer INSTANCE = new FontRenderer();
    public final int FONT_HEIGHT = 9;

    private FontRenderer() {}

    private static Font font() {
        return net.minecraft.client.Minecraft.getInstance().font;
    }

    public int drawString(final String text, final int x, final int y, final int color) {
        return drawString(text, x, y, color, false);
    }

    public int drawStringWithShadow(final String text, final int x, final int y, final int color) {
        return drawString(text, x, y, color, true);
    }

    public int drawString(final String text, final int x, final int y, final int color, final boolean shadow) {
        Gfx.text(text, x, y, color, shadow);
        return x + getStringWidth(text);
    }

    public int getStringWidth(final String text) {
        return text == null ? 0 : font().width(text);
    }

    public String trimStringToWidth(final String text, final int width) {
        return font().plainSubstrByWidth(text, width);
    }

    public String trimStringToWidth(final String text, final int width, final boolean reverse) {
        return font().plainSubstrByWidth(text, width, reverse);
    }

    public List<String> listFormattedStringToWidth(final String text, final int width) {
        final List<String> out = new ArrayList<>();
        // A wrapped line goes on in the colour and style it broke off in, as 1.7.10's did.
        String carried = "";
        for (final String line : text.split("\n", -1)) {
            for (final FormattedText part : font().getSplitter()
                .splitLines(line, width, net.minecraft.network.chat.Style.EMPTY)) {
                //#if >=26.4
                final String cut = carried + part.getString(Integer.MAX_VALUE);
                //#else
                final String cut = carried + part.getString();
                //#endif
                out.add(cut);
                carried = formatAtEnd(cut);
            }
            if (line.isEmpty()) out.add("");
        }
        return out;
    }

    /** The legacy codes in force at the end of {@code text}: the last colour, and the styles since. */
    private static String formatAtEnd(final String text) {
        final StringBuilder codes = new StringBuilder();
        for (int i = 0; i + 1 < text.length(); i++) {
            if (text.charAt(i) != '\u00a7') continue;
            final char code = Character.toLowerCase(text.charAt(++i));
            if (code == 'r' || Character.digit(code, 16) >= 0) codes.setLength(0);
            if (code != 'r') codes.append('\u00a7')
                .append(code);
        }
        return codes.toString();
    }
}
