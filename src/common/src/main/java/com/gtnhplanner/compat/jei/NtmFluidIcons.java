package com.gtnhplanner.compat.jei;

import java.lang.reflect.Method;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.compat.mc.Fluid;
import com.gtnhplanner.compat.mc.FluidStack;

/**
 * NTM Continuum puts fluids in its recipe slots as items: an {@code hbm:fluid_icon} that carries the fluid and its
 * millibuckets. NTM NEXT uses real JEI fluids and needs none of this.
 */
final class NtmFluidIcons {

    private static boolean looked;
    private static Method type, amount, vanilla;
    private static Method kind, make;

    private NtmFluidIcons() {}

    /** The fluid an icon stands for, or null for any other item. */
    static FluidStack read(final ItemStack stack) {
        if (!"hbm:fluid_icon".equals(BuiltInRegistries.ITEM.getKey(stack.getItem())
            .toString())) return null;
        find();
        if (vanilla == null) return null;
        try {
            final net.minecraft.world.level.material.Fluid fluid = (net.minecraft.world.level.material.Fluid) vanilla
                .invoke(null, type.invoke(null, stack));
            if (fluid == null || fluid == net.minecraft.world.level.material.Fluids.EMPTY) return null;
            final int mb = (Integer) amount.invoke(null, stack);
            // An icon without an amount stands for the fluid itself: a bucket, as a viewer's fluid is.
            return new FluidStack(Fluid.of(fluid), mb > 0 ? mb : (int) FluidStack.BUCKET);
        } catch (final ReflectiveOperationException | RuntimeException e) {
            GtnhPlanner.LOG.warn("Could not read an NTM fluid icon", e);
            return null;
        }
    }

    /** The icon NTM's recipe pages hold for a fluid; empty when there is none. */
    static ItemStack of(final net.minecraft.world.level.material.Fluid fluid) {
        find();
        if (make == null) return ItemStack.EMPTY;
        try {
            final ItemStack icon = (ItemStack) make.invoke(null, kind.invoke(null, fluid));
            final FluidStack held = read(icon);
            return held != null && held.getFluid()
                .vanilla() == fluid ? icon : ItemStack.EMPTY;
        } catch (final ReflectiveOperationException | RuntimeException e) {
            GtnhPlanner.LOG.warn("Could not make an NTM fluid icon", e);
            return ItemStack.EMPTY;
        }
    }

    private static synchronized void find() {
        if (looked) return;
        looked = true;
        if (!BuiltInRegistries.ITEM.keySet()
            .stream()
            .anyMatch(
                id -> id.toString()
                    .equals("hbm:fluid_icon")))
            return;
        try {
            type = Class.forName("com.hbm.items.ModDataComponents")
                .getMethod("fluid", ItemStack.class);
            amount = Class.forName("com.hbm.items.ModDataComponents")
                .getMethod("fluidAmount", ItemStack.class);
            vanilla = Class.forName("com.hbm.inventory.fluid.Fluids")
                .getMethod("toVanilla", Class.forName("com.hbm.inventory.fluid.FluidType"));
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            GtnhPlanner.LOG.warn("This NTM's fluid icons cannot be read; its fluids count as items", e);
        }
        try {
            final Class<?> fluidType = Class.forName("com.hbm.inventory.fluid.FluidType");
            kind = Class.forName("com.hbm.inventory.fluid.Fluids")
                .getMethod("fromVanilla", net.minecraft.world.level.material.Fluid.class);
            make = Class.forName("com.hbm.items.machine.ItemFluidIcon")
                .getMethod("make", fluidType);
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            GtnhPlanner.LOG.warn("This NTM's fluid icons cannot be made; its pages are looked up by fluid only", e);
        }
    }
}
