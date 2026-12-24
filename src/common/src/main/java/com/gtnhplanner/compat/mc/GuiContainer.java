package com.gtnhplanner.compat.mc;

/** A screen with an area of its own: what it covers is kept clear of the recipe viewer's lists. */
public class GuiContainer extends GuiScreen {

    private int coveredWidth, coveredHeight;

    protected void setCovered(final int width, final int height) {
        coveredWidth = width;
        coveredHeight = height;
    }

    public int coveredWidth() {
        return coveredWidth;
    }

    public int coveredHeight() {
        return coveredHeight;
    }
}
