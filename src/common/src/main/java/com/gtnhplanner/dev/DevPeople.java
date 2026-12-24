package com.gtnhplanner.dev;

import com.gtnhplanner.ui.live.Peers;

/** The source's stand-in collaborators for its dev harness; never wanted here. */
public final class DevPeople {

    private DevPeople() {}

    public static boolean wanted() {
        return false;
    }

    public static void drive(final Peers peers) {}
}
