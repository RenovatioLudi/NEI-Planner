package com.gtnhplanner.nei;

import com.gtnhplanner.compat.mc.Item;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.nei.Recipe;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.flowchart.Port;

/**
 * A tag slot's first item is often another mod's (Immersive Engineering's gold plate in Create's precision mechanism).
 * A new card takes the item of the recipe's own mod where the slot lists one.
 */
public final class OwnModInputs {

    private OwnModInputs() {}

    public static void apply(final Node node) {
        final Recipe.RecipeId id = node.recipeId;
        if (id == null) return;
        String mod = mod(id.name);
        if (mod == null || "minecraft".equals(mod)) mod = mod(id.category);
        if (mod == null || "minecraft".equals(mod)) return;
        for (int i = 0; i < node.inputs.size(); i++) {
            final Port<?> port = node.inputs.get(i);
            if (!port.hasChoices() || mod.equals(modOf(port.own()))) continue;
            for (final Object alt : port.getAlternatives()) {
                if (mod.equals(modOf(alt))) {
                    node.pickInput(i, port.keyOf(alt));
                    break;
                }
            }
        }
    }

    private static String modOf(final Object resource) {
        return resource instanceof final ItemStack stack ? mod(Item.itemRegistry.getNameForObject(stack.getItem()))
            : null;
    }

    /** The namespace of a registry name, null when it has none. */
    private static String mod(final String name) {
        final int colon = name == null ? -1 : name.indexOf(':');
        return colon > 0 ? name.substring(0, colon) : null;
    }
}
