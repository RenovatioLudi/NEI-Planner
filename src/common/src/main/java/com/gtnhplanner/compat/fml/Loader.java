package com.gtnhplanner.compat.fml;

import com.gtnhplanner.compat.Platform;

public final class Loader {

    private Loader() {}

    public static boolean isModLoaded(final String id) {
        return Platform.isModLoaded(id);
    }
}
