package com.gtnhplanner.compat;

import java.nio.file.Path;
import java.util.function.Predicate;

/** The few things each loader answers for itself; the loader's entrypoint fills them in. */
public final class Platform {

    private static Predicate<String> modLoaded = id -> false;
    private static Path configDir = Path.of("config");

    private Platform() {}

    public static void init(final Predicate<String> loaded, final Path config) {
        modLoaded = loaded;
        configDir = config;
    }

    public static boolean isModLoaded(final String id) {
        return modLoaded.test(id);
    }

    /** Whether there is a recipe viewer to read from: JEI, or NEI Rewrite, which carries JEI's API. */
    public static boolean hasViewer() {
        return isModLoaded("jei") || isModLoaded("notenoughitems");
    }

    /** What text calls the recipe viewer: NEI when NEI Rewrite is in, else JEI. */
    public static String viewer() {
        return isModLoaded("notenoughitems") ? "NEI" : "JEI";
    }

    public static Path configDir() {
        return configDir;
    }
}
