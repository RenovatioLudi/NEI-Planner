package com.gtnhplanner.compat.mc;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;

/**
 * Forge's container registry, as far as the planner asks: here the containers are the fluids' buckets and Tech
 * Reborn's cells.
 */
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
        final List<FluidContainerData> out = new ArrayList<>(cells());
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
        // Every cell may be one item, told apart by what it holds.
        for (final FluidContainerData data : cells()) if (data.filledContainer.isItemEqual(stack)) return data.fluid;
        for (final FluidContainerData data : getRegisteredFluidContainerData())
            if (data.emptyContainer.getItem()
                .vanilla() == Items.BUCKET && data.filledContainer.getItem() == stack.getItem()) return data.fluid;
        return null;
    }

    public static ItemStack drainFluidContainer(final ItemStack stack) {
        for (final FluidContainerData data : cells())
            if (data.filledContainer.isItemEqual(stack)) return data.emptyContainer.copy();
        return getFluidForFilledItem(stack) == null ? null : new ItemStack(Item.of(Items.BUCKET));
    }

    private static List<FluidContainerData> cells;

    /** Tech Reborn's filled cells, read through its empty cell by name; none without the mod. */
    private static synchronized List<FluidContainerData> cells() {
        if (cells != null) return cells;
        final List<FluidContainerData> out = new ArrayList<>();
        if (Item.itemRegistry.getObject("techreborn:cell") instanceof final Item cell) try {
            final net.minecraft.world.item.Item item = cell.vanilla();
            final Method full = item.getClass()
                .getMethod("getFull", net.minecraft.world.level.material.Fluid.class);
            final Method held = item.getClass()
                .getMethod("getFluid", net.minecraft.world.item.ItemStack.class);
            final ItemStack empty = new ItemStack(cell);
            for (final net.minecraft.world.level.material.Fluid fluid : BuiltInRegistries.FLUID) {
                if (!fluid.isSource(fluid.defaultFluidState())) continue;
                if (full.invoke(item, fluid) instanceof final net.minecraft.world.item.ItemStack filled
                    && !filled.isEmpty()
                    && held.invoke(filled.getItem(), filled) == fluid)
                    out.add(
                        new FluidContainerData(
                            new FluidStack(Fluid.of(fluid), BUCKET_VOLUME),
                            ItemStack.of(filled),
                            empty));
            }
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            com.gtnhplanner.GtnhPlanner.LOG.warn("Could not read Tech Reborn's cells", e);
        }
        return cells = out;
    }
}
