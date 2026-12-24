package com.gtnhplanner.data.provider.mods;

import javax.annotation.Nullable;

/** Every mod reader. */
public final class ModReaders {

    /** One line per mod. */
    static final ModReader[] ALL = {
        new TechRebornReader(),
        new ModernIndustrializationReader(),
        new ImmersiveEngineeringReader(),
        new OccultismReader(),
        new ArsNouveauReader(),
        new BotaniaReader(),
        new CreateReader(),
        new MekanismReader(),
    };

    private ModReaders() {}

    /** The reader of a JEI category, or null. */
    @Nullable
    public static ModReader of(final String uid) {
        for (final ModReader reader : ALL) if (reader.takes(uid)) return reader;
        return null;
    }
}
