package com.gtnhplanner.compat.mc;

/** Blending is always the normal kind in GUI drawing, which is all the planner asks for. */
public final class OpenGlHelper {

    private OpenGlHelper() {}

    public static void glBlendFunc(final int src, final int dst, final int srcAlpha, final int dstAlpha) {}
}
