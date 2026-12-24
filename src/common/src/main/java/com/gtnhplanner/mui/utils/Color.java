package com.gtnhplanner.mui.utils;

/** ARGB colour helpers. */
public final class Color {

    private Color() {}

    public static int getAlpha(final int argb) {
        return argb >>> 24;
    }

    public static int withAlpha(final int argb, final int alpha) {
        return argb & 0x00FFFFFF | (alpha & 0xFF) << 24;
    }

    public static int withAlpha(final int argb, final float alpha) {
        return withAlpha(argb, (int) (alpha * 255));
    }

    public static float[] RGBtoHSB(final int r, final int g, final int b, final float[] out) {
        return java.awt.Color.RGBtoHSB(r, g, b, out);
    }

    public static int HSBtoRGB(final float h, final float s, final float b) {
        return java.awt.Color.HSBtoRGB(h, s, b);
    }

    public static int getRed(final int argb) {
        return argb >> 16 & 0xFF;
    }

    public static int getGreen(final int argb) {
        return argb >> 8 & 0xFF;
    }

    public static int getBlue(final int argb) {
        return argb & 0xFF;
    }

    public static int argb(final int r, final int g, final int b, final int a) {
        return (a & 0xFF) << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF;
    }

    public static int rgb(final int r, final int g, final int b) {
        return argb(r, g, b, 255);
    }

    public static float getLuminance(final int argb) {
        final float r = getRed(argb) / 255f, g = getGreen(argb) / 255f, b = getBlue(argb) / 255f;
        return (float) Math.sqrt(0.299f * r * r + 0.587f * g * g + 0.114f * b * b);
    }
}
