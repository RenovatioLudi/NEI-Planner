package com.gtnhplanner.mui.integration.recipeviewer;

/** A widget that shows an item or fluid the recipe viewer can look up with R and U. */
public interface RecipeViewerIngredientProvider {

    /** The stack under the mouse, or null. */
    com.gtnhplanner.compat.mc.ItemStack getStackForRecipeViewer();

    /** The same stack for the bookmark key, which opens no page and so must not remember what was asked. */
    default com.gtnhplanner.compat.mc.ItemStack getStackToBookmark() {
        return getStackForRecipeViewer();
    }
}
