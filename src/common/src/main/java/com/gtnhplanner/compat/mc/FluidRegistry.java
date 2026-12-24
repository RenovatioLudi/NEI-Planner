package com.gtnhplanner.compat.mc;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluids;

public final class FluidRegistry {

    public static final Fluid WATER = Fluid.of(Fluids.WATER);

    private FluidRegistry() {}

    public static Fluid getFluid(final String name) {
        if (name.startsWith(Fluid.OTHER)) return Fluid.other(name);
        final ResourceLocation loc;
        try {
            loc = new ResourceLocation(name);
        } catch (final RuntimeException e) {
            return null;
        }
        return BuiltInRegistries.FLUID.getOptional(loc.id())
            .filter(f -> f != Fluids.EMPTY)
            .map(Fluid::of)
            .orElse(null);
    }

    public static FluidStack getFluidStack(final String name, final int amount) {
        final Fluid fluid = getFluid(name);
        return fluid == null ? null : new FluidStack(fluid, amount);
    }
}
