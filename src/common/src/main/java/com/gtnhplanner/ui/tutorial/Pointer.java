package com.gtnhplanner.ui.tutorial;

/** The tour comes in a later version. */
public final class Pointer {

    private Pointer() {}

    public static volatile boolean typing;

    public static boolean held(final int key) {
        return false;
    }

    public static int windowX(final int real) {
        return real;
    }

    public static int windowY(final int real) {
        return real;
    }
}
