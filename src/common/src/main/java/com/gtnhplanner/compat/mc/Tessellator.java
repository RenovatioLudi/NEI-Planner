package com.gtnhplanner.compat.mc;

import com.gtnhplanner.compat.gl.Gfx;

/**
 * 1.7.10's tessellator for the two shapes the planner sends through it: flat quads in colours, and axis-aligned
 * textured quads of the bound texture.
 */
public final class Tessellator {

    public static final Tessellator instance = new Tessellator();

    private float[] xy = new float[16];
    private float[] uv = new float[16];
    private int[] colors = new int[8];
    private int count;
    private int color = -1;
    private boolean textured;

    private Tessellator() {}

    public void startDrawingQuads() {
        count = 0;
        color = -1;
        textured = false;
    }

    public void setColorRGBA(final int r, final int g, final int b, final int a) {
        color = a << 24 | r << 16 | g << 8 | b;
    }

    public void setColorRGBA_I(final int rgb, final int a) {
        color = a << 24 | rgb & 0xFFFFFF;
    }

    public void setColorOpaque_I(final int rgb) {
        color = 0xFF000000 | rgb;
    }

    public void addVertex(final double x, final double y, final double z) {
        grow();
        xy[2 * count] = (float) x;
        xy[2 * count + 1] = (float) y;
        colors[count] = color;
        count++;
    }

    public void addVertexWithUV(final double x, final double y, final double z, final double u, final double v) {
        textured = true;
        grow();
        uv[2 * count] = (float) u;
        uv[2 * count + 1] = (float) v;
        addVertex(x, y, z);
    }

    private void grow() {
        if (count < colors.length) return;
        colors = java.util.Arrays.copyOf(colors, count * 2);
        xy = java.util.Arrays.copyOf(xy, count * 4);
        uv = java.util.Arrays.copyOf(uv, count * 4);
    }

    public int draw() {
        if (textured) {
            final ResourceLocation bound = Minecraft.getMinecraft()
                .getTextureManager()
                .bound();
            for (int q = 0; q + 3 < count; q += 4) {
                float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
                float u0 = 0, v0 = 0, u1 = 0, v1 = 0;
                for (int i = q; i < q + 4; i++) {
                    x0 = Math.min(x0, xy[2 * i]);
                    y0 = Math.min(y0, xy[2 * i + 1]);
                    x1 = Math.max(x1, xy[2 * i]);
                    y1 = Math.max(y1, xy[2 * i + 1]);
                }
                for (int i = q; i < q + 4; i++) {
                    if (xy[2 * i] == x0) u0 = uv[2 * i];
                    else u1 = uv[2 * i];
                    if (xy[2 * i + 1] == y0) v0 = uv[2 * i + 1];
                    else v1 = uv[2 * i + 1];
                }
                Gfx.texture(bound, x0, y0, x1 - x0, y1 - y0, u0, v0, u1, v1);
            }
        } else {
            final float[] tri = new float[count * 3];
            final int[] argb = new int[count * 3 / 2];
            int n = 0;
            for (int q = 0; q + 3 < count; q += 4) {
                for (final int i : new int[] { q, q + 1, q + 2, q, q + 2, q + 3 }) {
                    tri[2 * n] = xy[2 * i];
                    tri[2 * n + 1] = xy[2 * i + 1];
                    argb[n] = colors[i];
                    n++;
                }
            }
            Gfx.triangles(tri, argb, n);
        }
        final int drawn = count;
        count = 0;
        return drawn;
    }
}
