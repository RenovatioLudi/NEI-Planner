package com.gtnhplanner.compat.gl;

import com.gtnhplanner.compat.jei.JeiFluids;
import com.gtnhplanner.compat.jei.JeiIngredients;
import com.gtnhplanner.compat.mc.FluidStack;

//#if >=26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif

/** A fluid's still picture at 16 by 16, tint included, drawn by the recipe viewer. */
final class FluidSprites {

    private FluidSprites() {}

    //#if >=26.1.2
    static void draw(final GuiGraphicsExtractor g, final FluidStack fluid) {
    //#else
    static void draw(final GuiGraphics g, final FluidStack fluid) {
    //#endif
        if (fluid.getFluid().isIngredient()) JeiIngredients.render(g, fluid.getFluid().getName());
        else JeiFluids.render(g, fluid.getFluid().vanilla());
    }
}
