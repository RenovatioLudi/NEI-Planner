package com.gtnhplanner.mui.screen.viewport;

/** A uniform scale and a shift: local to screen is {@code p * s + (x, y)}. */
public record Transform(float s, float x, float y) {

    public static final Transform NONE = new Transform(1, 0, 0);

    public Transform translate(final float dx, final float dy) {
        return new Transform(s, x + dx * s, y + dy * s);
    }

    public Transform scale(final float k) {
        return new Transform(s * k, x, y);
    }

    public float toLocalX(final float screen) {
        return (screen - x) / s;
    }

    public float toLocalY(final float screen) {
        return (screen - y) / s;
    }
}
