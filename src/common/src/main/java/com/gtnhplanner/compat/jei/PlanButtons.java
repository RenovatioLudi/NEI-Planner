package com.gtnhplanner.compat.jei;

import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.registration.IAdvancedRegistration;

/**
 * The plan button's registration, in a class of its own: an older JEI has no recipe buttons to add to, and naming them
 * in the plugin itself would stop the whole plugin from loading there.
 */
final class PlanButtons {

    private PlanButtons() {}

    static void register(final IAdvancedRegistration registration, final IDrawable mark) {
        registration.addRecipeButtonFactory(new mezz.jei.api.recipe.advanced.IRecipeButtonControllerFactory() {

            @Override
            public <T> mezz.jei.api.gui.buttons.IIconButtonController createButtonController(
                final mezz.jei.api.gui.IRecipeLayoutDrawable<T> layout) {
                return new PlanButtonController(layout, mark);
            }
        });
    }
}
