package com.gtnhplanner.mui.screen;

/** What a screen asks of the recipe viewer. */
public final class UISettings {

    private final Viewer viewer = new Viewer();

    public Viewer getRecipeViewerSettings() {
        return viewer;
    }

    public static final class Viewer {

        private boolean enabled;

        public void enable() {
            enabled = true;
        }

        public boolean isEnabled() {
            return enabled;
        }
    }
}
