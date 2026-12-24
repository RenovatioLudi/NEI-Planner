package com.gtnhplanner.mui.api.layout;

/** The transform a viewport puts on its children. */
public interface IViewportStack {

    void pushMatrix();

    void popMatrix();

    void translate(float x, float y);

    void scale(float x, float y);

    default void translate(final double x, final double y) {
        translate((float) x, (float) y);
    }

    default void scale(final double x, final double y) {
        scale((float) x, (float) y);
    }

    /** The screen point in the current local coordinates. */
    int unTransformX(float x, float y);

    int unTransformY(float x, float y);

    /** The local point on the screen. */
    int transformX(float x, float y);

    int transformY(float x, float y);
}
