package com.gtnhplanner.compat.nei;

import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.ItemStack;

/** One slot of a recipe: an item with what else would do, or a fluid. */
public final class PositionedStack {

    public final ItemStack item;
    public final ItemStack[] items;
    public final FluidStack fluid;

    public PositionedStack(final ItemStack[] items) {
        this.items = items;
        this.item = items.length == 0 ? null : items[0];
        this.fluid = null;
    }

    public PositionedStack(final FluidStack fluid) {
        this.items = new ItemStack[0];
        this.item = null;
        this.fluid = fluid;
    }
}
