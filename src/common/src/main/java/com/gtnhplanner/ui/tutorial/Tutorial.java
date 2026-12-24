package com.gtnhplanner.ui.tutorial;

/** The tour comes in a later version. */
public final class Tutorial {

    private Tutorial() {}

    public static boolean active() {
        return false;
    }

    public static void start() {
        if (com.gtnhplanner.ui.Planner.screenOf(com.gtnhplanner.compat.mc.Minecraft.getMinecraft().currentScreen)
            instanceof final com.gtnhplanner.ui.BoardScreen board) board.notYet();
    }
}
