package com.gtnhplanner.compat.mc;

/** 1.7.10's fluid stack, in millibuckets. */
public final class FluidStack {

    /** Millibuckets to the bucket. */
    public static final long BUCKET = 1000;

    private final Fluid fluid;
    public int amount;
    /** Exact millibuckets when fractional (e.g. Fabric's 81000 droplets/bucket); NaN when integer {@link #amount}. */
    public double exactAmount = Double.NaN;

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
        final FluidStack copy = new FluidStack(fluid, amount);
        copy.exactAmount = exactAmount;
        return copy;
    }

    @Override
    public String toString() {
        return amount + "mB " + fluid.getName();
    }
}
