package com.gtnhplanner.compat.jei;

import mezz.jei.api.recipe.category.IRecipeCategory;

/** One of GregTech CEu's categories: its recipes keep numbers that JEI's slots do not show. */
public final class GtRecipeHandler<R> extends JeiHandler<R> {

    GtRecipeHandler(final IRecipeCategory<R> category) {
        super(category);
    }

    /** The GTRecipe behind a number. */
    public Object raw(final int number) {
        return recipe(number);
    }
}
