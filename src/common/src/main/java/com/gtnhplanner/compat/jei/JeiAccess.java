package com.gtnhplanner.compat.jei;

import mezz.jei.api.runtime.IJeiRuntime;

/** The recipe viewer's runtime (JEI, or NEI Rewrite through JEI's API), once it has one. */
public final class JeiAccess {

    private static IJeiRuntime runtime;

    private JeiAccess() {}

    public static IJeiRuntime runtime() {
        return runtime;
    }

    public static void set(final IJeiRuntime value) {
        runtime = value;
        JeiRecipes.clear();
    }
}
