package com.gtnhplanner.compat.mc;

//#if <26.1.2
import java.lang.reflect.Method;
//#endif

import net.minecraft.core.registries.BuiltInRegistries;

/**
 * What another mod keeps beside an item's id, where 1.7.10 used the damage value: a Botania brew and, before 26.1, the
 * fluid in a Tech Reborn cell. Both are read by name, as neither mod is on the compile path.
 */
public final class ModVariants {

    /** Botania's key, in the stack's NBT on 1.20.1 and in its custom data after. */
    private static final String BREW = "brewKey";

    //#if <26.1.2
    private static final String CELL = "techreborn.items.DynamicCellItem";
    //#endif

    private ModVariants() {}

    /** The brew or fluid id of a stack; null when it has neither. */
    static String of(final net.minecraft.world.item.ItemStack stack) {
        //#if <26.1.2
        if (isCell(stack)) {
            final Object held = call(stack.getItem(), "getFluid", net.minecraft.world.item.ItemStack.class, stack);
            return held instanceof final net.minecraft.world.level.material.Fluid fluid
                && fluid != net.minecraft.world.level.material.Fluids.EMPTY ? BuiltInRegistries.FLUID.getKey(fluid)
                    .toString() : null;
        }
        //#endif
        //#if >=26.1.2
        final var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        final String brew = data == null ? ""
            : data.copyTag()
                .getStringOr(BREW, "");
        //#elif >=1.21.1
        final var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        final String brew = data == null ? ""
            : data.copyTag()
                .getString(BREW);
        //#else
        final var tag = stack.getTag();
        final String brew = tag == null ? "" : tag.getString(BREW);
        //#endif
        return brew.isEmpty() ? null : brew;
    }

    /**
     * The stack a key's variant names: {@code stack} with that brew, or a cell filled with that fluid. Null when the
     * item takes neither.
     */
    static net.minecraft.world.item.ItemStack set(final net.minecraft.world.item.ItemStack stack, final String id) {
        //#if <26.1.2
        if (isCell(stack)) {
            for (final net.minecraft.world.level.material.Fluid fluid : BuiltInRegistries.FLUID) if (id.equals(
                BuiltInRegistries.FLUID.getKey(fluid)
                    .toString())) {
                        final net.minecraft.world.item.ItemStack filled = cell(fluid);
                        return filled.isEmpty() ? stack : filled;
                    }
            return stack;
        }
        //#endif
        if (!"botania".equals(
            BuiltInRegistries.ITEM.getKey(stack.getItem())
                .getNamespace()))
            return null;
        //#if >=1.21.1
        final net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putString(BREW, id);
        stack.set(
            net.minecraft.core.component.DataComponents.CUSTOM_DATA,
            net.minecraft.world.item.component.CustomData.of(tag));
        //#else
        stack.getOrCreateTag()
            .putString(BREW, id);
        //#endif
        return stack;
    }

    //#if <26.1.2
    /** Tech Reborn's cell filled with a fluid, as its recipe pages hold it; empty without the mod. */
    public static net.minecraft.world.item.ItemStack cell(final net.minecraft.world.level.material.Fluid fluid) {
        if (Item.itemRegistry.getObject("techreborn:cell") instanceof final Item item
            && isCell(new net.minecraft.world.item.ItemStack(item.vanilla()))
            && call(item.vanilla(), "getFull", net.minecraft.world.level.material.Fluid.class, fluid)
                instanceof final net.minecraft.world.item.ItemStack filled)
            return filled;
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    private static boolean isCell(final net.minecraft.world.item.ItemStack stack) {
        return CELL.equals(
            stack.getItem()
                .getClass()
                .getName());
    }

    /** A public method of one parameter; null when there is none or it fails. */
    private static Object call(final Object target, final String name, final Class<?> type, final Object argument) {
        try {
            final Method method = target.getClass()
                .getMethod(name, type);
            method.setAccessible(true);
            return method.invoke(target, argument);
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }
    //#endif
}
