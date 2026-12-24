package com.gtnhplanner.compat.gl;

/**
 * The GL 1.1 calls the planner makes, onto {@link Gfx}. The fixed-function switches (lighting, depth, blending, the
 * texture unit) have nothing to set on a modern GUI and do nothing.
 */
public final class GL11 {

    private GL11() {}

    public static final int GL_ALL_ATTRIB_BITS = 0xFFFFF, GL_ALPHA_TEST = 0x0BC0, GL_BLEND = 0x0BE2,
        GL_COLOR_BUFFER_BIT = 0x4000, GL_COLOR_MATERIAL = 0x0B57, GL_COMPILE = 0x1300, GL_CURRENT_BIT = 1,
        GL_DEPTH_BUFFER_BIT = 0x100, GL_DEPTH_TEST = 0x0B71, GL_ENABLE_BIT = 0x2000, GL_LIGHTING = 0x0B50,
        GL_LIGHTING_BIT = 0x40, GL_LINEAR = 0x2601, GL_MODELVIEW = 0x1700, GL_MODELVIEW_MATRIX = 0x0BA6, GL_MODULATE = 0x2100,
        GL_PROJECTION = 0x1701, GL_SCISSOR_BIT = 0x80000, GL_SCISSOR_TEST = 0x0C11, GL_STENCIL_BUFFER_BIT = 0x400,
        GL_STENCIL_TEST = 0x0B90, GL_TEXTURE_2D = 0x0DE1, GL_TEXTURE_BIT = 0x40000, GL_TEXTURE_ENV = 0x2300,
        GL_TEXTURE_ENV_MODE = 0x2200, GL_TEXTURE_MAG_FILTER = 0x2800, GL_TEXTURE_MIN_FILTER = 0x2801,
        GL_RGB = 0x1907, GL_UNSIGNED_BYTE = 0x1401;

    public static void glPushMatrix() {
        Gfx.push();
    }

    public static void glPopMatrix() {
        Gfx.pop();
    }

    public static void glTranslatef(final float x, final float y, final float z) {
        Gfx.translate(x, y);
    }

    public static void glScalef(final float x, final float y, final float z) {
        Gfx.scale(x, y);
    }

    public static void glRotatef(final float angle, final float x, final float y, final float z) {
        if (z != 0) Gfx.rotate(angle * Math.signum(z));
    }

    public static void glColor4f(final float r, final float g, final float b, final float a) {
        Gfx.color(r, g, b, a);
    }

    public static void glEnable(final int cap) {}

    public static void glDisable(final int cap) {}

    public static void glDepthMask(final boolean write) {}

    public static void glColorMask(final boolean r, final boolean g, final boolean b, final boolean a) {}

    /** The clips open at each push, for the pop to go back to. */
    private static final java.util.Deque<Integer> CLIPS = new java.util.ArrayDeque<>();

    public static void glPushAttrib(final int mask) {
        CLIPS.push(Gfx.scissorDepth());
    }

    public static void glPopAttrib() {
        if (CLIPS.isEmpty()) return;
        final int depth = CLIPS.pop();
        while (Gfx.scissorDepth() > depth) Gfx.popScissor();
    }

    /** Only used to draw unseen: an empty clip until the next pop. */
    public static void glScissor(final int x, final int y, final int w, final int h) {
        Gfx.pushScissor(x, y, w, h);
    }

    public static void glTexEnvi(final int target, final int name, final int value) {}

    public static void glTexParameteri(final int target, final int name, final int value) {}

    public static void glBindTexture(final int target, final int id) {}

    public static int glGenLists(final int range) {
        return Gfx.newList();
    }

    public static void glNewList(final int list, final int mode) {
        Gfx.startList(list);
    }

    public static void glEndList() {
        Gfx.endList();
    }

    public static void glCallList(final int list) {
        Gfx.callList(list);
    }

    public static void glDeleteLists(final int list, final int range) {
        Gfx.deleteList(list);
    }

    /** The modelview matrix, column by column, as GL hands it out. */
    public static void glGetFloat(final int name, final java.nio.FloatBuffer out) {
        if (name != GL_MODELVIEW_MATRIX) return;
        final float[] m = Gfx.matrix();
        for (int i = 0; i < 16; i++) out.put(i, i % 5 == 0 ? 1 : 0);
        out.put(0, m[0]);
        out.put(1, m[1]);
        out.put(4, m[2]);
        out.put(5, m[3]);
        out.put(12, m[4]);
        out.put(13, m[5]);
    }
}
