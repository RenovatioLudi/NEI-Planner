package com.gtnhplanner.machines.game;

import com.gtnhplanner.data.flowchart.Node;
import javax.annotation.Nullable;

/** The Extreme Entity Crusher's cards; MobsInfo and kubatech are not on these versions. */
public final class EecCards {

    private EecCards() {}

    public static boolean isEec(@Nullable final Node node) {
        return false;
    }

    public static String mob(final Node node) {
        return null;
    }

    public static String mobName(final Node node) {
        return null;
    }

    public static String gated(final Node node) {
        return "";
    }
}
