package com.gtnhplanner.compat.nei;

import com.gtnhplanner.compat.gl.Keyboard;
import com.gtnhplanner.compat.mc.GuiScreen;
import com.gtnhplanner.nei.NEIPlanConfig;
import com.gtnhplanner.ui.PlannerSettings;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.level.storage.LevelResource;

/** The parts of NEI's own settings the planner reads, without NEI. */
public final class NEIClientConfig {

    private NEIClientConfig() {}

    public static Setting getSetting(final String key) {
        return new Setting();
    }

    /** No option of NEI's: every one is at its default. */
    public static final class Setting {

        public int getIntValue(final int fallback) {
            return fallback;
        }
    }

    // A bind is kept as NEI kept one: the key's code with marks for its modifiers, matched exactly.
    public static final int CTRL_HASH = 1 << 24, SHIFT_HASH = 1 << 25, ALT_HASH = 1 << 26;
    private static final int CODE = CTRL_HASH - 1;

    /** The bind as rebound in the planner's settings, else NEI's default for it; 0 for none. */
    public static int getKeyBinding(final String key) {
        final int fallback = NEIPlanConfig.ConfigUndoKey.KEY.equals(key) ? CTRL_HASH | Keyboard.KEY_Z
            : NEIPlanConfig.ConfigRedoKey.KEY.equals(key) ? CTRL_HASH | SHIFT_HASH | Keyboard.KEY_Z
                : CTRL_HASH | Keyboard.KEY_Y;
        return PlannerSettings.keyBind(key, fallback);
    }

    public static void setKeyBinding(final String key, final int bind) {
        PlannerSettings.setKeyBind(key, bind);
    }

    /** The marks of the modifiers held now. */
    public static int heldModifiers() {
        return (GuiScreen.isCtrlKeyDown() ? CTRL_HASH : 0) | (GuiScreen.isShiftKeyDown() ? SHIFT_HASH : 0)
            | (Keyboard.isKeyDown(Keyboard.KEY_LMENU) || Keyboard.isKeyDown(Keyboard.KEY_RMENU) ? ALT_HASH : 0);
    }

    /** Whether {@code keyCode} is the bind's key, down with exactly the bind's modifiers. */
    public static boolean isKeyHashDown(final String key, final int keyCode) {
        final int bind = getKeyBinding(key), code = bind & CODE;
        return code != 0 && code == keyCode && Keyboard.isKeyDown(code) && bind == (code | heldModifiers());
    }

    /** The bind as people say it, "Ctrl+Shift+Z"; "" for none. */
    public static String getKeyName(final String key) {
        final int bind = getKeyBinding(key), code = bind & CODE;
        if (code == 0) return "";
        //#if <=26.2
        final InputConstants.Type type = InputConstants.Type.KEYSYM;
        //#else
        final InputConstants.Type type = InputConstants.Type.KEYBOARD;
        //#endif
        final String name = type.getOrCreate(code)
            .getDisplayName()
            .getString();
        return ((bind & CTRL_HASH) != 0 ? "Ctrl+" : "") + ((bind & SHIFT_HASH) != 0 ? "Shift+" : "")
            + ((bind & ALT_HASH) != 0 ? "Alt+" : "")
            + (name.length() == 1 ? name.toUpperCase(Locale.ROOT) : name);
    }

    private static String worldPath;

    /**
     * The folder of the world whose plans are loaded. It stays until the next world is joined, so the plans are saved
     * where they came from after the world has gone.
     */
    public static String getWorldPath() {
        return worldPath != null ? worldPath : currentWorld();
    }

    public static void setWorld(final String path) {
        worldPath = path;
    }

    /** NEI's folder name for the world being played: {@code local/<save>} or {@code remote/<address>}. */
    public static String currentWorld() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null) return "local/" + mc.getSingleplayerServer()
            .getWorldPath(LevelResource.ROOT)
            .toAbsolutePath()
            .normalize()
            .getFileName();
        final ServerData server = mc.getCurrentServer();
        return server == null ? null : "remote/" + server.ip.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
