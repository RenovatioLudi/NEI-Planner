package com.gtnhplanner.compat.gl;

import com.gtnhplanner.compat.mc.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;

/** LWJGL 2's keyboard by its names, holding this game version's key codes (GLFW, or SDL from 26.3). */
public final class Keyboard {

    private Keyboard() {}

    public static final int KEY_NONE = 0;
    public static final int KEY_A = InputConstants.KEY_A;
    public static final int KEY_Y = InputConstants.KEY_Y;
    public static final int KEY_Z = InputConstants.KEY_Z;
    public static final int KEY_C = InputConstants.KEY_C;
    public static final int KEY_D = InputConstants.KEY_D;
    public static final int KEY_G = InputConstants.KEY_G;
    public static final int KEY_S = InputConstants.KEY_S;
    public static final int KEY_V = InputConstants.KEY_V;
    public static final int KEY_W = InputConstants.KEY_W;
    public static final int KEY_X = InputConstants.KEY_X;
    public static final int KEY_ADD = InputConstants.KEY_ADD;
    //#if >=26.3
    public static final int KEY_SUBTRACT = 86;
    //#else
    public static final int KEY_SUBTRACT = 333;
    //#endif
    public static final int KEY_EQUALS = InputConstants.KEY_EQUALS;
    public static final int KEY_MINUS = InputConstants.KEY_MINUS;
    public static final int KEY_BACK = InputConstants.KEY_BACKSPACE;
    public static final int KEY_DELETE = InputConstants.KEY_DELETE;
    public static final int KEY_DOWN = InputConstants.KEY_DOWN;
    public static final int KEY_UP = InputConstants.KEY_UP;
    public static final int KEY_LEFT = InputConstants.KEY_LEFT;
    public static final int KEY_RIGHT = InputConstants.KEY_RIGHT;
    public static final int KEY_END = InputConstants.KEY_END;
    public static final int KEY_HOME = InputConstants.KEY_HOME;
    public static final int KEY_PRIOR = InputConstants.KEY_PAGEUP;
    public static final int KEY_NEXT = InputConstants.KEY_PAGEDOWN;
    public static final int KEY_ESCAPE = InputConstants.KEY_ESCAPE;
    public static final int KEY_RETURN = InputConstants.KEY_RETURN;
    public static final int KEY_NUMPADENTER = InputConstants.KEY_NUMPADENTER;
    public static final int KEY_TAB = InputConstants.KEY_TAB;
    public static final int KEY_LSHIFT = InputConstants.KEY_LSHIFT;
    public static final int KEY_RSHIFT = InputConstants.KEY_RSHIFT;
    public static final int KEY_LCONTROL = InputConstants.KEY_LCONTROL;
    public static final int KEY_RCONTROL = InputConstants.KEY_RCONTROL;
    public static final int KEY_LMENU = InputConstants.KEY_LALT;
    public static final int KEY_RMENU = InputConstants.KEY_RALT;

    public static boolean isKeyDown(final int key) {
        if (key <= 0) return false;
        return Minecraft.getMinecraft()
            .isKeyDown(key);
    }

    private static long eventAt;

    /** A key or a typed character has arrived from the game. */
    public static void newEvent() {
        eventAt = System.nanoTime();
    }

    /** When the event being handled arrived: the same for everything that hears it. */
    public static long getEventNanoseconds() {
        return eventAt;
    }
}
