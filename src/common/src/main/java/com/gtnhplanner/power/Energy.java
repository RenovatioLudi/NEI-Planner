package com.gtnhplanner.power;

/**
 * EU or HE as a resource: what a generator's output port holds. Per craft, and a generator's craft is one second, so the
 * amount is per second (twenty times EU/t), as every flow is; only the display turns it into EU/t. HE is NTM's power,
 * a resource of its own: it never mixes with EU. Nothing consumes either through a port (machines draw power through
 * their EU/t), so their wires only ever end on drawers.
 */
public final class Energy {

    /** The drawer and overview key of EU. */
    public static final String KEY = "power:eu";
    /** The drawer and overview key of HE. */
    public static final String HE_KEY = "power:he";
    public static final String NAME = "EU";
    /** The website's power amber (its POWER button's text-amber-400). */
    public static final int AMBER = 0xFBBF24;

    public double perCraft;
    public final boolean he;

    public Energy(final double perCraft) {
        this(perCraft, false);
    }

    public Energy(final double perCraft, final boolean he) {
        this.perCraft = perCraft;
        this.he = he;
    }

    public String key() {
        return he ? HE_KEY : KEY;
    }

    /** Whether a resource key is EU or HE. */
    public static boolean isKey(final String key) {
        return KEY.equals(key) || HE_KEY.equals(key);
    }

    /** The unit a power figure is read in, with its space: " EU/t" or " HE/t". */
    public static String unit(final String key) {
        return HE_KEY.equals(key) ? " HE/t" : " EU/t";
    }

    public static String name(final String key) {
        return HE_KEY.equals(key) ? "HE" : NAME;
    }
}
