package com.gtnhplanner.mui.integration.recipeviewer;

/** A widget that shows an item or fluid the recipe viewer can look up with R and U. */
public interface RecipeViewerIngredientProvider {

    /** The stack under the mouse, or null. */
    com.gtnhplanner.compat.mc.ItemStack getStackForRecipeViewer();
}
