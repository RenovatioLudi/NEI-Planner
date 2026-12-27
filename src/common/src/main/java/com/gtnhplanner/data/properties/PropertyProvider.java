package com.gtnhplanner.data.properties;

import java.util.List;
import java.util.Map;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.gtnhplanner.api.RecipePropertyAPI;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.flowchart.Port;

import com.gtnhplanner.compat.nei.PositionedStack;
import com.gtnhplanner.compat.nei.IRecipeHandler;

public interface PropertyProvider {

    void register();

    default Map<RecipeProperty<?>, Object> extract(final Node node, final IRecipeHandler handler,
        final int recipeIndex) {
        for (final PositionedStack ps : handler.getIngredientStacks(recipeIndex)) add(node.inputs, ps);
        add(node.outputs, handler.getResultStack(recipeIndex));
        // JEI has no fuel slots: whatever follows the first product is a product too.
        for (final PositionedStack ps : handler.getOtherStacks(recipeIndex)) add(node.outputs, ps);

        return Map.of();
    }

    private static void add(final List<Port<?>> ports, final PositionedStack ps) {
        if (ps == null) return;
        if (ps.fluid != null) {
            final Port<?> port = new Port<>(RecipePropertyAPI.FLUID, ps.fluid.copy(), 1.f);
            if (!Double.isNaN(ps.fluid.exactAmount)) port.setExactAmount(ps.fluid.exactAmount);
            ports.add(port);
        }
        else if (ps.item != null && ps.item.stackSize > 0)
            ports.add(new Port<>(RecipePropertyAPI.ITEM, ps.item.copy(), 1.f));
    }

    @Nullable
    default String getProfileId(final IRecipeHandler handler, final int recipeIndex) {
        return null;
    }

    default boolean canCraft(final IRecipeHandler handler, final int recipeIndex) {
        return true;
    }

    @Nonnull
    default String getExtractorName() {
        return getClass().getSimpleName();
    }
}
