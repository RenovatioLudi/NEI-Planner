package com.gtnhplanner.nei;

/** The names of the planner's NEI options and binds. */
public final class NEIPlanConfig {

    private NEIPlanConfig() {}

    public static class ConfigItemColumns {

        public static String KEY = "neiplanner.item_columns";
        public static int min = 6;
        public static int max = Integer.MAX_VALUE;
        public static int defVal = 9;
    }

    public static class ConfigBurnableOverride {

        public static String KEY = "neiplanner.burnable_override";
        public static int OFF = 0;
        public static int ON = 1;
    }

    public static class ConfigUndoKey {

        public static String KEY = "neiplanner.undo";
    }

    public static class ConfigRedoKey {

        public static String KEY = "neiplanner.redo";
    }

    public static class ConfigRedoAltKey {

        public static String KEY = "neiplanner.redo_alt";
    }
}
