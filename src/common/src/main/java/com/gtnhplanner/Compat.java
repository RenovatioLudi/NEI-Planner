package com.gtnhplanner;

import com.gtnhplanner.api.RecipePropertyAPI;
import com.gtnhplanner.data.MachineProfileRegistry;
import com.gtnhplanner.data.provider.DefaultProvider;
import com.gtnhplanner.data.provider.GtceuProvider;
import com.gtnhplanner.data.provider.NtmProvider;
import com.gtnhplanner.data.provider.VanillaProvider;
import com.gtnhplanner.data.provider.mods.ModProvider;

/**
 * The GTNH mods the planner has readers for. None is on these versions in the form it read, so their flags stay false
 * and the code guarded by them never runs.
 */
public enum Compat {

    GREGTECH("gregtech"),
    CROPSNH("cropsnh");

    public final String modid;
    public final boolean isLoaded;

    Compat(final String modid) {
        this.modid = modid;
        this.isLoaded = false;
    }

    public static void init() {
        MachineProfileRegistry.reset();
        RecipePropertyAPI.reset();
        DefaultProvider.INSTANCE.register();
        new VanillaProvider().register();
        NtmProvider.INSTANCE.register();
        ModProvider.INSTANCE.register();
        GtceuProvider.INSTANCE.register();
    }
}
