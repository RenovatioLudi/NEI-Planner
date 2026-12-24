package com.gtnhplanner.compat.mc;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;

/** Forge's container registry, as far as the planner asks: here the containers are the fluids' buckets. */
public final class FluidContainerRegistry {

    public static final int BUCKET_VOLUME = 1000;
    public static final ItemStack EMPTY_BUCKET = null;

    private FluidContainerRegistry() {}

    public static final class FluidContainerData {

        public final FluidStack fluid;
        public final ItemStack filledContainer, emptyContainer;

        FluidContainerData(final FluidStack fluid, final ItemStack filled, final ItemStack empty) {
            this.fluid = fluid;
            this.filledContainer = filled;
            this.emptyContainer = empty;
        }
    }

    /** The item that holds a bucket of the fluid, or air. */
    static net.minecraft.world.item.Item bucketOf(final net.minecraft.world.level.material.Fluid fluid) {
        //#if >=26.4
        final var key = fluid.getBucket();
        return key == null ? Items.AIR
            : BuiltInRegistries.ITEM.getOptional(key)
                .orElse(Items.AIR);
        //#else
        return fluid.getBucket();
        //#endif
    }

    public static ItemStack fillFluidContainer(final FluidStack fluid, final ItemStack empty) {
        final net.minecraft.world.item.Item bucket = bucketOf(fluid.getFluid()
            .vanilla());
        return bucket == Items.AIR ? null : new ItemStack(Item.of(bucket));
    }

    public static List<FluidContainerData> getRegisteredFluidContainerData() {
        final List<FluidContainerData> out = new ArrayList<>();
        for (final net.minecraft.world.level.material.Fluid fluid : BuiltInRegistries.FLUID) {
            // A flowing fluid names the same bucket as its source.
            if (!fluid.isSource(fluid.defaultFluidState())) continue;
            final net.minecraft.world.item.Item bucket = bucketOf(fluid);
            if (bucket == Items.AIR) continue;
            out.add(
                new FluidContainerData(
                    new FluidStack(Fluid.of(fluid), BUCKET_VOLUME),
                    new ItemStack(Item.of(bucket)),
                    new ItemStack(Item.of(Items.BUCKET))));
        }
        return out;
    }

    public static FluidStack getFluidForFilledItem(final ItemStack stack) {
        for (final FluidContainerData data : getRegisteredFluidContainerData())
            if (data.filledContainer.getItem() == stack.getItem()) return data.fluid;
        return null;
    }

    public static ItemStack drainFluidContainer(final ItemStack stack) {
        return getFluidForFilledItem(stack) == null ? null : new ItemStack(Item.of(Items.BUCKET));
    }
}
