package com.gtnhplanner.compat.jei;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.gtnhplanner.compat.nei.IRecipeHandler;
import com.gtnhplanner.compat.nei.PositionedStack;

import mezz.jei.api.recipe.category.IRecipeCategory;

/** One JEI category as an NEI handler: its recipes are numbered as the planner meets them. */
public class JeiHandler<R> implements IRecipeHandler {

    private final IRecipeCategory<R> category;
    private final List<R> recipes = new ArrayList<>();
    private final Map<R, Integer> numbers = new IdentityHashMap<>();
    private final Map<Integer, JeiRecipes.Slots> slots = new HashMap<>();

    JeiHandler(final IRecipeCategory<R> category) {
        this.category = category;
    }

    public IRecipeCategory<R> category() {
        return category;
    }

    public R recipe(final int number) {
        return recipes.get(number);
    }

    public int number(final R recipe) {
        return numbers.computeIfAbsent(recipe, r -> {
            recipes.add(r);
            return recipes.size() - 1;
        });
    }

    private JeiRecipes.Slots slots(final int number) {
        return slots.computeIfAbsent(number, n -> JeiRecipes.read(category, recipes.get(n)));
    }

    @Override
    public String getRecipeName() {
        return category.getTitle()
            .getString();
    }

    @Override
    public String getOverlayIdentifier() {
        return category.getRecipeType()
            .getUid()
            .toString();
    }

    @Override
    public int numRecipes() {
        return recipes.size();
    }

    @Override
    public List<PositionedStack> getIngredientStacks(final int recipe) {
        return slots(recipe).inputs();
    }

    @Override
    public PositionedStack getResultStack(final int recipe) {
        final List<PositionedStack> out = slots(recipe).outputs();
        return out.isEmpty() ? null : out.get(0);
    }

    @Override
    public List<PositionedStack> getOtherStacks(final int recipe) {
        final List<PositionedStack> out = slots(recipe).outputs();
        return out.size() < 2 ? List.of() : out.subList(1, out.size());
    }
}
