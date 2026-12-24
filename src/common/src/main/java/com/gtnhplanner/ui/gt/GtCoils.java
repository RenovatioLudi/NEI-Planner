package com.gtnhplanner.ui.gt;

import com.gtnhplanner.compat.gtceu.GtceuGame;
import com.gtnhplanner.compat.mc.ItemStack;
import java.util.ArrayList;
import java.util.List;

/** GregTech CEu's heating coils as the card shows them; none without it. */
public final class GtCoils {

    private GtCoils() {}

    public record Coil(String name, int heat, ItemStack stack) {}

    private static List<Coil> coils;

    public static List<Coil> all() {
        if (coils != null) return coils;
        final List<Coil> out = new ArrayList<>();
        for (final GtceuGame.CoilInfo c : GtceuGame.coils()) {
            final ItemStack stack = ItemStack.of(c.stack());
            if (stack != null) out.add(new Coil(stack.getDisplayName(), c.heat(), stack));
        }
        if (!out.isEmpty()) coils = out;
        return out;
    }

    /** The coil of that heat, else the best below it; null when there is none. */
    public static Coil forHeat(final int heat) {
        Coil best = null;
        for (final Coil c : all()) if (c.heat() <= heat) best = c;
        return best;
    }
}
