package com.gtnhplanner.compat.jei;

import mezz.jei.api.recipe.category.IRecipeCategory;

/** One of HBM's Nuclear Tech Mod's categories: its recipes keep numbers that JEI's slots do not show. */
public final class NtmRecipeHandler<R> extends JeiHandler<R> {

    NtmRecipeHandler(final IRecipeCategory<R> category) {
        super(category);
    }

    /** The recipe object behind a number, as NTM registered it. */
    public Object raw(final int number) {
        final Object r = recipe(number);
        //#if >=1.21.1
        if (r instanceof final net.minecraft.world.item.crafting.RecipeHolder<?> holder) return holder.value();
        //#endif
        return r;
    }

    /** The category's path, "assembly_machine" for hbm:assembly_machine. */
    public String path() {
        final String uid = getOverlayIdentifier();
        return uid.substring(uid.indexOf(':') + 1);
    }
}
