package com.gtnhplanner.dev;

/** The source's frame timings for its dev harness; never on here. */
public final class DevPerf {

    private DevPerf() {}

    public static boolean on() {
        return false;
    }

    public static void time(final String what, final long nanos) {}
}
