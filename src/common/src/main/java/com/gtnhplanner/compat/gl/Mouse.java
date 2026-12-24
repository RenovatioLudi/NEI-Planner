package com.gtnhplanner.compat.gl;

import com.gtnhplanner.compat.mc.Minecraft;

/** LWJGL 2's mouse position: window pixels from the bottom left. */
public final class Mouse {

    private Mouse() {}

    public static int getX() {
        return (int) Minecraft.getMinecraft()
            .mouseX();
    }

    public static int getY() {
        final Minecraft mc = Minecraft.getMinecraft();
        return mc.displayHeight - (int) mc.mouseY() - 1;
    }
}
