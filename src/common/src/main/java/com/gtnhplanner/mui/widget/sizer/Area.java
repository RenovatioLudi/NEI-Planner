package com.gtnhplanner.mui.widget.sizer;

/** A widget's box: where it sits on the screen, its size, and where it sits in its parent. */
public class Area {

    public int x, y, width, height;
    public int rx, ry;

    public Area() {}

    public Area(final int x, final int y, final int width, final int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public void set(final int x, final int y, final int width, final int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public boolean isInside(final int mx, final int my) {
        return mx >= x && my >= y && mx < x + width && my < y + height;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int w() {
        return width;
    }

    public int h() {
        return height;
    }

    public int ex() {
        return x + width;
    }

    public int ey() {
        return y + height;
    }
}
