package com.gtnhplanner.compat;

/** Java 21's {@code Math.clamp}, for the version that runs on Java 17. */
public final class Maths {

    private Maths() {}

    public static int clamp(final long value, final int min, final int max) {
        return (int) Math.min(max, Math.max(value, min));
    }

    public static long clamp(final long value, final long min, final long max) {
        return Math.min(max, Math.max(value, min));
    }

    public static float clamp(final float value, final float min, final float max) {
        return Math.min(max, Math.max(value, min));
    }

    public static double clamp(final double value, final double min, final double max) {
        return Math.min(max, Math.max(value, min));
    }
}
