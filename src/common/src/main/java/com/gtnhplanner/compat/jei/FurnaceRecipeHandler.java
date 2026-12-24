package com.gtnhplanner.compat.jei;

import mezz.jei.api.recipe.category.IRecipeCategory;
//#if >=1.21.1
import net.minecraft.world.item.crafting.RecipeHolder;
//#endif
import net.minecraft.world.item.crafting.AbstractCookingRecipe;

/** Smelting, blasting, smoking, campfire cooking and brewing: the vanilla categories whose recipes take time. */
public final class FurnaceRecipeHandler<R> extends JeiHandler<R> {

    /** The time of a recipe that does not say its own. */
    private final int usual;

    FurnaceRecipeHandler(final IRecipeCategory<R> category, final int usual) {
        super(category);
        this.usual = usual;
    }

    /** The recipe's cooking time in ticks, or its machine's usual one. */
    public int cookingTicks(final int number) {
        Object recipe = recipe(number);
        //#if >=1.21.1
        if (recipe instanceof final RecipeHolder<?> holder) recipe = holder.value();
        //#endif
        if (recipe instanceof final AbstractCookingRecipe cooking) {
            //#if >=26.1.2
            return cooking.cookingTime();
            //#else
            return cooking.getCookingTime();
            //#endif
        }
        return usual;
    }
}
