package com.gtnhplanner.compat.jei;

import net.minecraft.world.level.material.Fluid;
//#if >=26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif

import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.runtime.IJeiRuntime;

/** The recipe viewer's fluids: it draws them with each loader's sprite and tint, and knows their colour. */
public final class JeiFluids {

    private JeiFluids() {}

    //#if >=26.1.2
    public static void render(final GuiGraphicsExtractor g, final Fluid fluid) {
    //#else
    public static void render(final GuiGraphics g, final Fluid fluid) {
    //#endif
        final IJeiRuntime runtime = JeiAccess.runtime();
        if (runtime != null) draw(runtime, runtime.getJeiHelpers().getPlatformFluidHelper(), g, fluid);
    }

    /** The fluid's main colour, 0xRRGGBB, or -1 when the viewer has none. */
    public static int color(final Fluid fluid) {
        final IJeiRuntime runtime = JeiAccess.runtime();
        return runtime == null ? -1 : colorOf(runtime, runtime.getJeiHelpers().getPlatformFluidHelper(), fluid);
    }

    private static <T> T bucket(final IPlatformFluidHelper<T> helper, final Fluid fluid) {
        //#if 1.20.1
        return helper.create(fluid, helper.bucketVolume());
        //#else
        return helper.create(fluid.builtInRegistryHolder(), helper.bucketVolume());
        //#endif
    }

    //#if >=26.1.2
    private static <T> void draw(final IJeiRuntime runtime, final IPlatformFluidHelper<T> helper,
        final GuiGraphicsExtractor g, final Fluid fluid) {
    //#else
    private static <T> void draw(final IJeiRuntime runtime, final IPlatformFluidHelper<T> helper, final GuiGraphics g,
        final Fluid fluid) {
    //#endif
        runtime.getIngredientManager()
            .getIngredientRenderer(helper.getFluidIngredientType())
            .render(g, bucket(helper, fluid));
    }

    private static <T> int colorOf(final IJeiRuntime runtime, final IPlatformFluidHelper<T> helper,
        final Fluid fluid) {
        for (final int argb : runtime.getIngredientManager()
            .getIngredientHelper(helper.getFluidIngredientType())
            .getColors(bucket(helper, fluid))) return argb & 0xFFFFFF;
        return -1;
    }
}
