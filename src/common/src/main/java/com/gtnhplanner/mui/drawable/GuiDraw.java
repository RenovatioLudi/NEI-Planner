package com.gtnhplanner.mui.drawable;

import com.gtnhplanner.compat.gl.Gfx;
import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.Gui;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.Minecraft;

/** ModularUI's drawing helpers the planner uses. */
public final class GuiDraw {

    private GuiDraw() {}

    public static void drawRect(final float x0, final float y0, final float w, final float h, final int color) {
        Gfx.fill(x0, y0, x0 + w, y0 + h, color);
    }

    public static void drawText(final String text, final float x, final float y, final float scale, final int color,
        final boolean shadow) {
        Gfx.push();
        Gfx.scale(scale, scale);
        // ModularUI placed text on whole pixels of the text's own size, cutting off the rest.
        final float unscale = 1 / scale;
        Minecraft.getMinecraft().fontRenderer
            .drawString(text, (int) (x * unscale), (int) (y * unscale), color, shadow);
        Gfx.pop();
    }

    public static void drawItem(final ItemStack item, final int x, final int y, final float width, final float height,
        final int z) {
        if (item == null) return;
        Gfx.push();
        Gfx.translate(x, y);
        Gfx.scale(width / 16f, height / 16f);
        Gfx.item(item, 0, 0);
        Gui.resetColor();
        Gfx.pop();
    }

    public static void drawFluidTexture(final FluidStack fluid, final float x0, final float y0, final float width,
        final float height, final float z) {
        if (fluid != null) Gfx.fluid(fluid, x0, y0, width, height);
    }
}
