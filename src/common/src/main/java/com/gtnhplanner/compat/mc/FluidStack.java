package com.gtnhplanner.compat.mc;

/** 1.7.10's fluid stack, in millibuckets. */
public final class FluidStack {

    /** Millibuckets to the bucket. */
    public static final long BUCKET = 1000;

    private final Fluid fluid;
    public int amount;

    public FluidStack(final Fluid fluid, final int amount) {
        this.fluid = fluid;
        this.amount = amount;
    }

    public FluidStack(final Fluid fluid, final int amount, final Object tag) {
        this(fluid, amount);
    }

    public Fluid getFluid() {
        return fluid;
    }

    public String getLocalizedName() {
        return fluid.getLocalizedName();
    }

    public boolean isFluidEqual(final FluidStack other) {
        return other != null && other.fluid == fluid;
    }

    public FluidStack copy() {
        return new FluidStack(fluid, amount);
    }

    @Override
    public String toString() {
        return amount + "mB " + fluid.getName();
    }
}
