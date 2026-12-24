package com.gtnhplanner.compat.nei;

import java.util.List;

public final class RecipeCatalysts {

    private RecipeCatalysts() {}

    /** The machines that run a handler's recipes: JEI's catalysts. */
    public static List<PositionedStack> getRecipeCatalysts(final IRecipeHandler handler) {
        return com.gtnhplanner.compat.jei.JeiRecipes.catalysts(handler);
    }
}
