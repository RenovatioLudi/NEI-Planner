package com.gtnhplanner.mui.drawable;

import com.gtnhplanner.compat.gl.Gfx;
import com.gtnhplanner.mui.screen.viewport.GuiContext;
import com.gtnhplanner.mui.widget.sizer.Area;

/** Clipping to rectangles, nested. */
public final class Stencil {

    private Stencil() {}

    /** Clips to the rectangle in the current GL coordinates, inside any clip already set. */
    public static void apply(final int x, final int y, final int w, final int h, final GuiContext context) {
        Gfx.pushScissor(x, y, w, h);
    }

    public static void applyAtZero(final Area area, final GuiContext context) {
        apply(0, 0, area.width, area.height, context);
    }

    public static void remove() {
        Gfx.popScissor();
    }

    /** Whether any of the widget's box, placed by the current matrix, can be seen. */
    public static boolean isInsideScissorArea(final Area area, final GuiContext context) {
        return Gfx.visible(area.width, area.height);
    }
}
