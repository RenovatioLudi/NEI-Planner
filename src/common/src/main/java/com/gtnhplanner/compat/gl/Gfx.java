package com.gtnhplanner.compat.gl;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.ResourceLocation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//#if >=26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
//#endif

/**
 * Where the 1.7.10 drawing calls end up: the frame's GUI graphics, the GL matrix and colour they set, nested clips and
 * display lists. Everything version dependent about drawing is here.
 */
public final class Gfx {

    private Gfx() {}

    //#if >=26.1.2
    private static GuiGraphicsExtractor g;
    //#else
    private static GuiGraphics g;
    //#endif

    /** The current matrix, kept alongside the pose for clips and culling: x' = a x + c y + e, y' = b x + d y + f. */
    private static float a = 1, b = 0, c = 0, d = 1, e = 0, f = 0;
    private static final Deque<float[]> MATRICES = new ArrayDeque<>();
    private static final Deque<int[]> SCISSORS = new ArrayDeque<>();
    /** The GL colour: what textured quads are tinted by. */
    private static float red = 1, green = 1, blue = 1, alpha = 1;
    private static int screenWidth, screenHeight;

    private static final Map<Integer, List<Runnable>> LISTS = new HashMap<>();
    private static int nextList = 1;
    private static List<Runnable> recording;

    //#if >=26.1.2
    public static void begin(final GuiGraphicsExtractor graphics) {
    //#else
    public static void begin(final GuiGraphics graphics) {
    //#endif
        g = graphics;
        round = null;
        a = d = 1;
        b = c = e = f = 0;
        MATRICES.clear();
        SCISSORS.clear();
        screenWidth = graphics.guiWidth();
        screenHeight = graphics.guiHeight();
        color(1, 1, 1, 1);
    }

    /** The current matrix, {a, b, c, d, e, f}: x' = a x + c y + e, y' = b x + d y + f. */
    static float[] matrix() {
        return new float[] { a, b, c, d, e, f };
    }

    public static void end() {
        while (!SCISSORS.isEmpty()) popScissor();
        while (!MATRICES.isEmpty()) pop();
        g = null;
    }

    public static boolean drawing() {
        return g != null;
    }

    //#if >=26.1.2
    public static GuiGraphicsExtractor graphics() {
    //#else
    public static GuiGraphics graphics() {
    //#endif
        return g;
    }

    // region matrix and colour

    public static void push() {
        if (recording != null) {
            recording.add(Gfx::push);
            return;
        }
        if (g == null) return;
        MATRICES.push(new float[] { a, b, c, d, e, f });
        //#if >=26.1.2
        g.pose().pushMatrix();
        //#else
        g.pose().pushPose();
        //#endif
    }

    public static void pop() {
        if (recording != null) {
            recording.add(Gfx::pop);
            return;
        }
        if (g == null || MATRICES.isEmpty()) return;
        final float[] m = MATRICES.pop();
        a = m[0];
        b = m[1];
        c = m[2];
        d = m[3];
        e = m[4];
        f = m[5];
        //#if >=26.1.2
        g.pose().popMatrix();
        //#else
        g.pose().popPose();
        //#endif
    }

    public static void translate(final float x, final float y) {
        if (recording != null) {
            recording.add(() -> translate(x, y));
            return;
        }
        if (g == null) return;
        e += a * x + c * y;
        f += b * x + d * y;
        //#if >=26.1.2
        g.pose().translate(x, y);
        //#else
        g.pose().translate(x, y, 0);
        //#endif
    }

    public static void scale(final float x, final float y) {
        if (recording != null) {
            recording.add(() -> scale(x, y));
            return;
        }
        if (g == null) return;
        a *= x;
        b *= x;
        c *= y;
        d *= y;
        //#if >=26.1.2
        g.pose().scale(x, y);
        //#else
        g.pose().scale(x, y, 1);
        //#endif
    }

    /** A turn in degrees about the screen's axis. */
    public static void rotate(final float degrees) {
        if (recording != null) {
            recording.add(() -> rotate(degrees));
            return;
        }
        if (g == null) return;
        final float rad = (float) Math.toRadians(degrees);
        final float cos = (float) Math.cos(rad), sin = (float) Math.sin(rad);
        final float na = a * cos + c * sin, nb = b * cos + d * sin;
        final float nc = c * cos - a * sin, nd = d * cos - b * sin;
        a = na;
        b = nb;
        c = nc;
        d = nd;
        //#if >=26.1.2
        g.pose().rotate(rad);
        //#else
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotation(rad));
        //#endif
    }

    public static void color(final float r, final float gr, final float bl, final float al) {
        if (recording != null) {
            recording.add(() -> color(r, gr, bl, al));
            return;
        }
        red = r;
        green = gr;
        blue = bl;
        alpha = al;
    }

    public static int colorArgb() {
        return clamp(alpha) << 24 | clamp(red) << 16 | clamp(green) << 8 | clamp(blue);
    }

    private static int clamp(final float v) {
        return Math.max(0, Math.min(255, Math.round(v * 255)));
    }

    // endregion

    // region clips

    /** The box as it lands on the screen: {x0, y0, x1, y1}. */
    private static int[] onScreen(final float x, final float y, final float w, final float h) {
        final float x0 = a * x + c * y + e, y0 = b * x + d * y + f;
        final float x1 = a * (x + w) + c * (y + h) + e, y1 = b * (x + w) + d * (y + h) + f;
        return new int[] { Math.round(Math.min(x0, x1)), Math.round(Math.min(y0, y1)), Math.round(Math.max(x0, x1)),
            Math.round(Math.max(y0, y1)) };
    }

    public static void pushScissor(final int x, final int y, final int w, final int h) {
        if (g == null) return;
        final int[] r = onScreen(x, y, w, h);
        final int[] top = SCISSORS.peek();
        if (top != null) {
            r[0] = Math.max(r[0], top[0]);
            r[1] = Math.max(r[1], top[1]);
            r[2] = Math.max(r[0], Math.min(r[2], top[2]));
            r[3] = Math.max(r[1], Math.min(r[3], top[3]));
        }
        SCISSORS.push(r);
        //#if >=26.1.2
        // The extractor would transform the clip by the pose and cut its far edge short at a fractional scale.
        g.pose().pushMatrix();
        g.pose().identity();
        g.enableScissor(r[0], r[1], r[2], r[3]);
        g.pose().popMatrix();
        //#else
        g.enableScissor(r[0], r[1], r[2], r[3]);
        //#endif
    }

    static int scissorDepth() {
        return SCISSORS.size();
    }

    public static void popScissor() {
        if (g == null || SCISSORS.isEmpty()) return;
        SCISSORS.pop();
        g.disableScissor();
    }

    /** Whether any of a box at the origin of the current matrix can be seen. */
    public static boolean visible(final int w, final int h) {
        if (g == null) return true;
        // A widget with no size still has children that may show: never cull it.
        if (w <= 0 || h <= 0) return true;
        final int[] r = onScreen(0, 0, w, h);
        final int[] top = SCISSORS.peek();
        final int left = top == null ? 0 : top[0], up = top == null ? 0 : top[1];
        final int right = top == null ? screenWidth : top[2], down = top == null ? screenHeight : top[3];
        return r[2] > left && r[0] < right && r[3] > up && r[1] < down;
    }

    // endregion

    // region round clip

    /** A round clip in screen pixels, {cx, cy, r}; null for none. */
    private static float[] round;

    /**
     * Clips what follows to a disc, in the current coordinates (a move and an even scale), as 1.7.10 stencilled the
     * round minimap. What crosses its edge is drawn a row at a time.
     */
    public static void pushRound(final float cx, final float cy, final float r) {
        if (g == null) return;
        round = new float[] { a * cx + c * cy + e, b * cx + d * cy + f, r * Math.abs(a) };
    }

    public static void popRound() {
        round = null;
    }

    private static final int INSIDE = 0, EDGE = 1, OUTSIDE = 2;

    /** Where the box (x, y, w, h) lies against the disc. */
    private static int roundSide(final float x, final float y, final float w, final float h) {
        final float x0 = a * x + e, y0 = d * y + f, x1 = a * (x + w) + e, y1 = d * (y + h) + f;
        final float cx = round[0], cy = round[1], r2 = round[2] * round[2];
        final float fx = Math.max(Math.abs(x0 - cx), Math.abs(x1 - cx)),
            fy = Math.max(Math.abs(y0 - cy), Math.abs(y1 - cy));
        if (fx * fx + fy * fy <= r2) return INSIDE;
        final float nx = cx - Math.max(Math.min(x0, x1), Math.min(cx, Math.max(x0, x1))),
            ny = cy - Math.max(Math.min(y0, y1), Math.min(cy, Math.max(y0, y1)));
        return nx * nx + ny * ny >= r2 ? OUTSIDE : EDGE;
    }

    /** Draws what has the box (x, y, w, h) through the disc's rows, each row of the same width in one go. */
    private static void rows(final float x, final float y, final float w, final float h, final Runnable draw) {
        final float[] disc = round;
        final float y0 = d * y + f, y1 = d * (y + h) + f, cx = disc[0], cy = disc[1], r = disc[2];
        final int from = (int) Math.floor(Math.max(Math.min(y0, y1), cy - r)),
            to = (int) Math.ceil(Math.min(Math.max(y0, y1), cy + r));
        round = null;
        try {
            int start = from, left = 0, right = 0;
            for (int row = from; row <= to; row++) {
                final float dy = row + 0.5f - cy;
                final float half = row == to ? 0 : (float) Math.sqrt(Math.max(0, r * r - dy * dy));
                final int l = Math.round(cx - half), rr = Math.round(cx + half);
                if (row > from && (l != left || rr != right || row == to)) {
                    if (right > left) {
                        pushScreenScissor(left, start, right, row);
                        draw.run();
                        popScissor();
                    }
                    start = row;
                }
                left = l;
                right = rr;
            }
        } finally {
            round = disc;
        }
    }

    /** Whether the box was dealt with by the round clip: left out, or drawn through it. */
    private static boolean rounded(final float x, final float y, final float w, final float h, final Runnable draw) {
        if (round == null) return false;
        final int side = roundSide(x, y, w, h);
        if (side == EDGE) rows(x, y, w, h, draw);
        return side != INSIDE;
    }

    /** A clip given in screen pixels, whatever the matrix. */
    private static void pushScreenScissor(final int x0, final int y0, final int x1, final int y1) {
        final int[] r = { x0, y0, x1, y1 };
        final int[] top = SCISSORS.peek();
        if (top != null) {
            r[0] = Math.max(r[0], top[0]);
            r[1] = Math.max(r[1], top[1]);
            r[2] = Math.max(r[0], Math.min(r[2], top[2]));
            r[3] = Math.max(r[1], Math.min(r[3], top[3]));
        }
        SCISSORS.push(r);
        //#if >=26.1.2
        g.pose().pushMatrix();
        g.pose().identity();
        g.enableScissor(r[0], r[1], r[2], r[3]);
        g.pose().popMatrix();
        //#else
        g.enableScissor(r[0], r[1], r[2], r[3]);
        //#endif
    }

    /** Triangles through the round clip, in their order: runs wholly inside drawn together. */
    private static void roundTriangles(final float[] xy, final int[] argb, final int count) {
        final float[] disc = round;
        int from = 0;
        for (int i = 0; i + 2 < count; i += 3) {
            final float x0 = Math.min(xy[2 * i], Math.min(xy[2 * i + 2], xy[2 * i + 4])),
                y0 = Math.min(xy[2 * i + 1], Math.min(xy[2 * i + 3], xy[2 * i + 5])),
                x1 = Math.max(xy[2 * i], Math.max(xy[2 * i + 2], xy[2 * i + 4])),
                y1 = Math.max(xy[2 * i + 1], Math.max(xy[2 * i + 3], xy[2 * i + 5]));
            final int side = roundSide(x0, y0, x1 - x0, y1 - y0);
            if (side == INSIDE) continue;
            run(xy, argb, from, i);
            from = i + 3;
            if (side != EDGE) continue;
            final float[] one = java.util.Arrays.copyOfRange(xy, 2 * i, 2 * i + 6);
            final int[] colors = java.util.Arrays.copyOfRange(argb, i, i + 3);
            rows(x0, y0, x1 - x0, y1 - y0, () -> triangles(one, colors, 3));
        }
        run(xy, argb, from, count / 3 * 3);
        round = disc;
    }

    /** The corners from {@code from} to {@code to}, inside the disc. */
    private static void run(final float[] xy, final int[] argb, final int from, final int to) {
        if (to - from < 3) return;
        final float[] disc = round;
        round = null;
        triangles(java.util.Arrays.copyOfRange(xy, 2 * from, 2 * to), java.util.Arrays.copyOfRange(argb, from, to),
            to - from);
        round = disc;
    }

    // endregion

    // region drawing

    /** What is drawn after this lies over what came before. */
    public static void nextLayer() {
        if (g == null) return;
        //#if >=26.1.2
        g.nextStratum();
        //#else
        g.flush();
        //#endif
    }

    public static void fill(final float x0, final float y0, final float x1, final float y1, final int argb) {
        if (recording != null) {
            recording.add(() -> fill(x0, y0, x1, y1, argb));
            return;
        }
        if (g == null || argb >>> 24 == 0) return;
        if (rounded(x0, y0, x1 - x0, y1 - y0, () -> fill(x0, y0, x1, y1, argb))) return;
        if (x0 == (int) x0 && y0 == (int) y0 && x1 == (int) x1 && y1 == (int) y1) {
            g.fill((int) x0, (int) y0, (int) x1, (int) y1, argb);
            return;
        }
        push();
        translate(x0, y0);
        scale(x1 - x0, y1 - y0);
        g.fill(0, 0, 1, 1, argb);
        pop();
    }

    /** A vertical gradient. */
    public static void gradient(final int x0, final int y0, final int x1, final int y1, final int top,
        final int bottom) {
        if (recording != null) {
            recording.add(() -> gradient(x0, y0, x1, y1, top, bottom));
            return;
        }
        if (g == null || rounded(x0, y0, x1 - x0, y1 - y0, () -> gradient(x0, y0, x1, y1, top, bottom))) return;
        g.fillGradient(x0, y0, x1, y1, top, bottom);
    }

    /** Flat triangles, each with a colour per corner, in the given order. */
    public static void triangles(final float[] xy, final int[] argb, final int count) {
        if (recording != null) {
            final float[] xyKept = java.util.Arrays.copyOf(xy, count * 2);
            final int[] colorKept = java.util.Arrays.copyOf(argb, count);
            recording.add(() -> triangles(xyKept, colorKept, count));
            return;
        }
        if (g == null || count < 3) return;
        if (round != null) {
            roundTriangles(xy, argb, count);
            return;
        }
        //#if >=26.1.2
        Triangles.submit(g, xy, argb, count, SCISSORS.peek());
        //#else
        final Matrix4f m = g.pose().last().pose();
        final VertexConsumer out = g.bufferSource().getBuffer(RenderType.gui());
        for (int i = 0; i + 2 < count; i += 3) {
            // The GUI's layer is quads: a triangle repeats its last corner.
            vertex(out, m, xy, argb, i);
            vertex(out, m, xy, argb, i + 1);
            vertex(out, m, xy, argb, i + 2);
            vertex(out, m, xy, argb, i + 2);
        }
        // Drawn now, in its turn and under the clip in force: textures do not wait in the buffer.
        g.flush();
        //#endif
    }

    //#if 1.20.1
    private static void vertex(final VertexConsumer out, final Matrix4f m, final float[] xy, final int[] argb,
        final int i) {
        final int c = argb[i];
        out.vertex(m, xy[2 * i], xy[2 * i + 1], 0).color(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF, c >>> 24)
            .endVertex();
    }
    //#elif <26.1.2
    private static void vertex(final VertexConsumer out, final Matrix4f m, final float[] xy, final int[] argb,
        final int i) {
        out.addVertex(m, xy[2 * i], xy[2 * i + 1], 0).setColor(argb[i]);
    }
    //#endif

    /** Part of a texture, u and v from 0 to 1, drawn into a rectangle and tinted by the GL colour. */
    public static void texture(final ResourceLocation loc, final float x, final float y, final float w, final float h,
        final float u0, final float v0, final float u1, final float v1) {
        if (recording != null) {
            recording.add(() -> texture(loc, x, y, w, h, u0, v0, u1, v1));
            return;
        }
        if (g == null || loc == null || w <= 0 || h <= 0) return;
        if (rounded(x, y, w, h, () -> texture(loc, x, y, w, h, u0, v0, u1, v1))) return;
        final int size = 4096;
        push();
        translate(x, y);
        scale(w / size, h / size);
        final int argb = colorArgb();
        final int uw = Math.round((u1 - u0) * size), vh = Math.round((v1 - v0) * size);
        //#if >=26.4
        g.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED, loc.id(), 0, 0, u0 * size, v0 * size, size, size, uw, vh,
            size, size, argb);
        //#elif >=26.1.2
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, loc.id(), 0, 0, u0 * size, v0 * size, size,
            size, uw, vh, size, size, argb);
        //#else
        RenderSystem.enableBlend();
        g.setColor((argb >> 16 & 0xFF) / 255f, (argb >> 8 & 0xFF) / 255f, (argb & 0xFF) / 255f, (argb >>> 24) / 255f);
        g.blit(loc.id(), 0, 0, size, size, u0 * size, v0 * size, uw, vh, size, size);
        g.setColor(1, 1, 1, 1);
        //#endif
        pop();
    }

    public static Font font() {
        return Minecraft.getInstance().font;
    }

    /** Text in the game's font; an alpha of zero means opaque, as 1.7.10 read it. */
    public static void text(final String s, final int x, final int y, final int color, final boolean shadow) {
        if (recording != null) {
            recording.add(() -> text(s, x, y, color, shadow));
            return;
        }
        if (g == null || s == null || s.isEmpty()) return;
        if (round != null && rounded(x, y, font().width(s), 9, () -> text(s, x, y, color, shadow))) return;
        final int argb = (color & 0xFC000000) == 0 ? color | 0xFF000000 : color;
        //#if >=26.1.2
        g.text(font(), s, x, y, argb, shadow);
        //#else
        g.drawString(font(), s, x, y, argb, shadow);
        if (shadow) {
            // Shadowed text sits a little nearer than flat drawing and writes depth, so a popup drawn later would
            // go under it. Forgetting the depth keeps 1.7.10's paint order.
            g.flush();
            RenderSystem.clear(256, Minecraft.ON_OSX);
        }
        //#endif
    }

    /** An item at 16 by 16, over whatever is under it and under what follows. */
    public static void item(final ItemStack stack, final int x, final int y) {
        if (recording != null) {
            recording.add(() -> item(stack, x, y));
            return;
        }
        if (g == null || stack == null || stack.vanilla().isEmpty()) return;
        if (rounded(x, y, 16, 16, () -> item(stack, x, y))) return;
        //#if >=26.1.2
        g.item(stack.vanilla(), x, y);
        //#else
        g.renderItem(stack.vanilla(), x, y);
        g.flush();
        // The item wrote depth; without this, what is drawn after would not cover it (1.7.10 drew in paint order).
        RenderSystem.clear(256, Minecraft.ON_OSX);
        //#endif
    }

    public static void fluid(final FluidStack fluid, final float x, final float y, final float w, final float h) {
        if (recording != null) {
            recording.add(() -> fluid(fluid, x, y, w, h));
            return;
        }
        if (g == null || fluid == null) return;
        if (rounded(x, y, w, h, () -> fluid(fluid, x, y, w, h))) return;
        push();
        translate(x, y);
        scale(w / 16f, h / 16f);
        FluidSprites.draw(g, fluid);
        pop();
    }

    // endregion

    // region display lists

    public static int newList() {
        return nextList++;
    }

    public static void startList(final int id) {
        final List<Runnable> list = new ArrayList<>();
        LISTS.put(id, list);
        recording = list;
    }

    public static void endList() {
        recording = null;
    }

    public static void callList(final int id) {
        final List<Runnable> list = LISTS.get(id);
        if (list != null) list.forEach(Runnable::run);
    }

    public static void deleteList(final int id) {
        LISTS.remove(id);
    }

    // endregion
}
