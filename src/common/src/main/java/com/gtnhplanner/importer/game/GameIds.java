package com.gtnhplanner.importer.game;

import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.Item;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.importer.FfIds;

/** Factory Flow's ids for the game's things. */
public final class GameIds {

    private GameIds() {}

    public static String itemId(final ItemStack stack) {
        return FfIds.itemId(String.valueOf(Item.itemRegistry.getNameForObject(stack.getItem())), stack.getItemDamage());
    }

    public static String fluidId(final FluidStack fluid) {
        return fluid.getFluid()
            .getName()
            .toLowerCase(java.util.Locale.ROOT);
    }
}
