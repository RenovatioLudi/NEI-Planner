package com.gtnhplanner.compat.mc;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.screens.Screen;

/** 1.7.10's screen: {@link McScreen} hands a modern screen's drawing and input on to one of these. */
public class GuiScreen {

    public int width, height;
    /** The modern screen this stands for, when it is not one of the planner's own. */
    private Screen foreign;

    public static GuiScreen foreign(final Screen screen) {
        final GuiScreen gui = new GuiScreen();
        gui.foreign = screen;
        gui.width = screen.width;
        gui.height = screen.height;
        return gui;
    }

    public Screen foreign() {
        return foreign;
    }

    public void setWorldAndResolution(final Minecraft mc, final int width, final int height) {
        this.width = width;
        this.height = height;
        initGui();
    }

    public void initGui() {}

    public void updateScreen() {}

    public void drawScreen(final int mouseX, final int mouseY, final float partialTicks) {}

    /** What draws over the recipe viewer's own parts. */
    public void drawForeground() {}

    public boolean mousePressed(final int mouseX, final int mouseY, final int button) {
        return false;
    }

    public boolean mouseReleased(final int mouseX, final int mouseY, final int button) {
        return false;
    }

    public boolean mouseDragged(final int mouseX, final int mouseY, final int button, final long sinceClick) {
        return false;
    }

    public boolean mouseScrolled(final int mouseX, final int mouseY, final double amount) {
        return false;
    }

    public boolean keyTyped(final char typedChar, final int keyCode) {
        return false;
    }

    public boolean keyReleased(final int keyCode) {
        return false;
    }

    public void onGuiClosed() {}

    /** Another screen has taken this one's place and may hand it back. */
    public void onGuiCovered() {}

    /** Whether a text box has the cursor. */
    public boolean typing() {
        return false;
    }

    public static boolean isCtrlKeyDown() {
        final Minecraft mc = Minecraft.getMinecraft();
        // The Command key on a Mac, as 1.7.10 had it.
        //#if >=26.1.2
        if (net.minecraft.util.Util.getPlatform() == net.minecraft.util.Util.OS.OSX)
        //#else
        if (net.minecraft.Util.getPlatform() == net.minecraft.Util.OS.OSX)
        //#endif
            //#if <26.1.2
            return mc.isKeyDown(InputConstants.KEY_LWIN) || mc.isKeyDown(InputConstants.KEY_RWIN);
            //#elif <26.3
            return mc.isKeyDown(InputConstants.KEY_LSUPER) || mc.isKeyDown(InputConstants.KEY_RSUPER);
            //#else
            return mc.isKeyDown(InputConstants.KEY_LGUI) || mc.isKeyDown(InputConstants.KEY_RGUI);
            //#endif
        return mc.isKeyDown(InputConstants.KEY_LCONTROL) || mc.isKeyDown(InputConstants.KEY_RCONTROL);
    }

    public static boolean isShiftKeyDown() {
        final Minecraft mc = Minecraft.getMinecraft();
        return mc.isKeyDown(InputConstants.KEY_LSHIFT) || mc.isKeyDown(InputConstants.KEY_RSHIFT);
    }

    public static String getClipboardString() {
        return net.minecraft.client.Minecraft.getInstance().keyboardHandler.getClipboard();
    }

    public static void setClipboardString(final String text) {
        net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(text);
    }
}
