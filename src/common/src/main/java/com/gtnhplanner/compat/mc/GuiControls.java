package com.gtnhplanner.compat.mc;

/** Minecraft's own controls screen, opened from the planner's settings. */
public final class GuiControls extends GuiScreen {

    private final GuiScreen parent;

    public GuiControls(final GuiScreen parent, final GameSettings settings) {
        this.parent = parent;
    }

    void open() {
        final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        final net.minecraft.client.gui.screens.Screen back = parent == null ? null : Minecraft.screen();
        //#if >=1.21.1
        Minecraft.setScreen(
            new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(back, mc.options));
        //#else
        Minecraft.setScreen(
            new net.minecraft.client.gui.screens.controls.KeyBindsScreen(back, mc.options));
        //#endif
    }
}
