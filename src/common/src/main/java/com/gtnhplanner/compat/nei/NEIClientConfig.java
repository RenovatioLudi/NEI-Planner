package com.gtnhplanner.compat.nei;

import com.gtnhplanner.compat.gl.Keyboard;
import com.gtnhplanner.compat.mc.GuiScreen;
import com.gtnhplanner.nei.NEIPlanConfig;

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

    /** NEI's binds at their defaults: undo Ctrl+Z, redo Ctrl+Shift+Z or Ctrl+Y, held now. */
    public static boolean isKeyHashDown(final String key) {
        // As NEI's binds, which match the modifiers exactly: Ctrl+Alt+Z is not undo.
        if (!GuiScreen.isCtrlKeyDown() || Keyboard.isKeyDown(Keyboard.KEY_LMENU)
            || Keyboard.isKeyDown(Keyboard.KEY_RMENU)) return false;
        final boolean shift = GuiScreen.isShiftKeyDown();
        if (NEIPlanConfig.ConfigUndoKey.KEY.equals(key)) return !shift && Keyboard.isKeyDown(Keyboard.KEY_Z);
        if (NEIPlanConfig.ConfigRedoKey.KEY.equals(key)) return shift && Keyboard.isKeyDown(Keyboard.KEY_Z);
        return !shift && Keyboard.isKeyDown(Keyboard.KEY_Y);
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
