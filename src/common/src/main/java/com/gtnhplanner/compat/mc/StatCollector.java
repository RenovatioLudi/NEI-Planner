package com.gtnhplanner.compat.mc;

import net.minecraft.client.resources.language.I18n;

public final class StatCollector {

    private StatCollector() {}

    public static String translateToLocal(final String key) {
        // Not I18n.get: it runs the text through String.format, which 1.7.10 did not here.
        return net.minecraft.locale.Language.getInstance()
            .getOrDefault(key);
    }

    public static String translateToLocalFormatted(final String key, final Object... args) {
        return I18n.get(key, args);
    }

    public static boolean canTranslate(final String key) {
        return net.minecraft.locale.Language.getInstance()
            .has(key);
    }
}
