package com.gtnhplanner.nei;

import com.gtnhplanner.compat.Platform;
import com.gtnhplanner.compat.jei.NeiExtras;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.flowchart.Port;

/** NEI's favorite items pick a new card's alternatives. Only NEI Rewrite has favorites; JEI leaves the card as is. */
public final class FavoriteInputs {

    private FavoriteInputs() {}

    /**
     * Sets each input of a new card whose slot takes several items, and whose item is not a favorite, to the first of
     * the others that is.
     */
    public static void apply(final Node node) {
        if (!Platform.isModLoaded("notenoughitems")) return;
        try {
            for (int i = 0; i < node.inputs.size(); i++) {
                final Port<?> port = node.inputs.get(i);
                if (!port.hasChoices() || port.getValue() instanceof final ItemStack held && NeiExtras.favorite(held))
                    continue;
                for (final Object alt : port.getAlternatives()) {
                    if (alt instanceof final ItemStack stack && NeiExtras.favorite(stack)) {
                        node.pickInput(i, port.keyOf(alt));
                        break;
                    }
                }
            }
        } catch (final LinkageError | RuntimeException ignored) {
            // A NEI Rewrite without the call, or favorites not loaded yet: the recipe's own items.
        }
    }
}
