package com.gtnhplanner.compat.nei;

import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.ItemStack;

public final class StackInfo {

    private StackInfo() {}

    /** The fluid a display stack stands for, as NEI's display items did. */
    public static FluidStack getFluid(final ItemStack stack) {
        if (stack == null) return null;
        // NEI counted a filled container as its fluid.
        return stack.fluid() != null ? stack.fluid()
            : com.gtnhplanner.compat.mc.FluidContainerRegistry.getFluidForFilledItem(stack);
    }
}
