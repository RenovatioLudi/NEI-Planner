package com.gtnhplanner.compat.nei;

/** A recipe: its handler and its place in it. */
public final class RecipeHandlerRef {

    public final IRecipeHandler handler;
    public final int recipeIndex;

    public RecipeHandlerRef(final IRecipeHandler handler, final int recipeIndex) {
        this.handler = handler;
        this.recipeIndex = recipeIndex;
    }

    public static RecipeHandlerRef of(final IRecipeHandler handler, final int recipeIndex) {
        return new RecipeHandlerRef(handler, recipeIndex);
    }

    /** The recipe a saved id names, or null when the viewer has none such. */
    public static RecipeHandlerRef of(final Recipe.RecipeId id) {
        return com.gtnhplanner.compat.jei.JeiRecipes.find(id);
    }
}
