package com.gtnhplanner.compat.mc;

import com.mojang.blaze3d.platform.Window;

public final class ScaledResolution {

    public ScaledResolution(final Minecraft mc, final int width, final int height) {}

    private static Window window() {
        return net.minecraft.client.Minecraft.getInstance()
            .getWindow();
    }

    public int getScaleFactor() {
        return (int) window().getGuiScale();
    }

    public int getScaledWidth() {
        return window().getGuiScaledWidth();
    }

    public int getScaledHeight() {
        return window().getGuiScaledHeight();
    }
}
