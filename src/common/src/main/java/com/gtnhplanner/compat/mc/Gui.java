package com.gtnhplanner.compat.mc;

import com.gtnhplanner.compat.gl.Gfx;

/** 1.7.10's Gui statics. */
public class Gui {

    public static void drawRect(int left, int top, int right, int bottom, final int color) {
        if (left > right) {
            final int t = left;
            left = right;
            right = t;
        }
        if (top > bottom) {
            final int t = top;
            top = bottom;
            bottom = t;
        }
        Gfx.fill(left, top, right, bottom, color);
    }

    public static void resetColor() {
        Gfx.color(1, 1, 1, 1);
    }
}
