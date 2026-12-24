package com.gtnhplanner.compat.nei;

import java.util.List;

/** NEI's recipe page holder, as far as the planner reads one. Each is a JEI category here. */
public interface IRecipeHandler {

    String getRecipeName();

    String getOverlayIdentifier();

    default String getHandlerId() {
        return getOverlayIdentifier();
    }

    int numRecipes();

    List<PositionedStack> getIngredientStacks(int recipe);

    /** The first product, or null. */
    PositionedStack getResultStack(int recipe);

    /** The products after the first: JEI has no fuel slots, so everything here is an output. */
    List<PositionedStack> getOtherStacks(int recipe);
}
