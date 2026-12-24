package com.gtnhplanner.compat.jei;

import java.util.List;

import mezz.jei.api.recipe.category.IRecipeCategory;

/** A category one of the planner's mod readers takes: the reader reads the recipe object behind JEI's slots. */
public final class ModRecipeHandler<R> extends JeiHandler<R> {

    ModRecipeHandler(final IRecipeCategory<R> category) {
        super(category);
    }

    /** The category's uid, "create:milling". */
    public String uid() {
        return getOverlayIdentifier();
    }

    /** The recipe object behind a number, as the mod registered it. */
    public Object raw(final int number) {
        return unwrap(recipe(number));
    }

    /** Every recipe of the category, hidden ones too: what a weighted pick's chance is out of. */
    public List<Object> all() {
        final var jei = JeiAccess.runtime();
        if (jei == null) return List.of();
        return jei.getRecipeManager()
            .createRecipeLookup(category().getRecipeType())
            .includeHidden()
            .get()
            .map(ModRecipeHandler::unwrap)
            .toList();
    }

    private static Object unwrap(final Object recipe) {
        //#if >=1.21.1
        if (recipe instanceof final net.minecraft.world.item.crafting.RecipeHolder<?> holder) return holder.value();
        //#endif
        return recipe;
    }
}
