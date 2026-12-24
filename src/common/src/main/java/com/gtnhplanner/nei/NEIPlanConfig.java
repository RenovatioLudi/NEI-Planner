package com.gtnhplanner.nei;

/** The names of the planner's NEI options and binds. */
public final class NEIPlanConfig {

    private NEIPlanConfig() {}

    public static class ConfigItemColumns {

        public static String KEY = "gtnhplanner.item_columns";
        public static int min = 6;
        public static int max = Integer.MAX_VALUE;
        public static int defVal = 9;
    }

    public static class ConfigBurnableOverride {

        public static String KEY = "gtnhplanner.burnable_override";
        public static int OFF = 0;
        public static int ON = 1;
    }

    public static class ConfigUndoKey {

        public static String KEY = "gtnhplanner.undo";
    }

    public static class ConfigRedoKey {

        public static String KEY = "gtnhplanner.redo";
    }

    public static class ConfigRedoAltKey {

        public static String KEY = "gtnhplanner.redo_alt";
    }
}
