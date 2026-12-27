package com.gtnhplanner.compat.mc;

import java.io.File;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

import net.minecraft.client.gui.screens.Screen;

/** 1.7.10's client object, read from the modern one each time it is asked for. */
public final class Minecraft {

    private static Minecraft instance;

    public final File mcDataDir;
    public int displayWidth, displayHeight;
    public GuiScreen currentScreen;
    public EntityPlayer thePlayer;
    public World theWorld;
    public final FontRenderer fontRenderer = FontRenderer.INSTANCE;
    public final GameSettings gameSettings = new GameSettings();
    private final TextureManager textures = new TextureManager();

    private Minecraft(final File dir) {
        mcDataDir = dir;
    }

    private static net.minecraft.client.Minecraft mc() {
        return net.minecraft.client.Minecraft.getInstance();
    }

    public static synchronized Minecraft getMinecraft() {
        if (instance == null) instance = new Minecraft(mc().gameDirectory);
        instance.read();
        return instance;
    }

    private void read() {
        final net.minecraft.client.Minecraft mc = mc();
        final Window window = mc.getWindow();
        if (window != null) {
            displayWidth = window.getWidth();
            displayHeight = window.getHeight();
        }
        final Screen screen = screen();
        if (screen == null) currentScreen = null;
        else if (screen instanceof final McScreen planner) currentScreen = planner.gui();
        else if (currentScreen == null || currentScreen.foreign() != screen) currentScreen = GuiScreen.foreign(screen);
        thePlayer = mc.player == null ? null : EntityPlayer.of(mc.player);
        theWorld = mc.level == null ? null : new World(mc.level);
    }

    public static Screen screen() {
        //#if >=26.2
        return mc().gui.screen();
        //#else
        return mc().screen;
        //#endif
    }

    public static void setScreen(final Screen screen) {
        //#if >=26.2
        mc().gui.setScreen(screen);
        //#else
        mc().setScreen(screen);
        //#endif
    }

    public void displayGuiScreen(final GuiScreen gui) {
        if (gui == null) setScreen(null);
        else if (gui.foreign() != null) setScreen(gui.foreign());
        else if (gui instanceof final GuiControls controls) controls.open();
        else if (gui instanceof final GuiContainer container) McScreen.open(container);
        read();
    }

    public IResourceManager getResourceManager() {
        return new IResourceManager() {};
    }

    public TextureManager getTextureManager() {
        return textures;
    }

    /** The mouse in window pixels, from the left. */
    public double mouseX() {
        final Window window = mc().getWindow();
        //#if >=26.4
        return mc().mouseHandler.getScaledXPos(window) * window.getWidth() / Math.max(1, window.getGuiScaledWidth());
        //#else
        return mc().mouseHandler.xpos() * window.getWidth() / Math.max(1, window.getScreenWidth());
        //#endif
    }

    /** The mouse in window pixels, from the top. */
    public double mouseY() {
        final Window window = mc().getWindow();
        //#if >=26.4
        return mc().mouseHandler.getScaledYPos(window) * window.getHeight() / Math.max(1, window.getGuiScaledHeight());
        //#else
        return mc().mouseHandler.ypos() * window.getHeight() / Math.max(1, window.getScreenHeight());
        //#endif
    }

    public boolean isKeyDown(final int code) {
        //#if >=26.3
        return InputConstants.isKeyDown(code);
        //#elif >=26.1.2
        return InputConstants.isKeyDown(mc().getWindow(), code);
        //#else
        return InputConstants.isKeyDown(mc().getWindow().getWindow(), code);
        //#endif
    }

    public boolean isMouseDown(final int button) {
        //#if >=26.4
        return false;
        //#elif >=26.3
        final var mouse = mc().mouseHandler;
        return switch (button) {
            case InputConstants.MOUSE_BUTTON_LEFT -> mouse.isLeftPressed();
            case InputConstants.MOUSE_BUTTON_RIGHT -> mouse.isRightPressed();
            case InputConstants.MOUSE_BUTTON_MIDDLE -> mouse.isMiddlePressed();
            default -> false;
        };
        //#elif >=26.1.2
        return org.lwjgl.glfw.GLFW.glfwGetMouseButton(mc().getWindow().handle(), button) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        //#else
        return org.lwjgl.glfw.GLFW.glfwGetMouseButton(mc().getWindow().getWindow(), button) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        //#endif
    }

    public boolean isInventoryKey(final int code) {
        //#if >=26.4
        return mc().options.keyInventory.matches(new net.minecraft.client.input.KeyEvent(code, 0, 0, false));
        //#elif >=26.1.2
        return mc().options.keyInventory.matches(new net.minecraft.client.input.KeyEvent(code, 0, 0));
        //#else
        return mc().options.keyInventory.matches(code, 0);
        //#endif
    }

    /** Milliseconds, from a clock that never goes back. */
    public static long getSystemTime() {
        return System.nanoTime() / 1_000_000L;
    }
}
