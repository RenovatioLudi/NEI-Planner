package com.gtnhplanner.data.provider;

import java.util.List;

import javax.annotation.Nullable;

import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.nei.RecipeHandlerRef;

/** The Extreme Entity Crusher's mobs; MobsInfo and kubatech are not on these versions. */
public final class MobDropsProvider {

    private MobDropsProvider() {}

    public record Choice(RecipeHandlerRef ref, String key, String name, @Nullable ItemStack icon, double health,
        boolean alwaysInfernal, List<String> drops) {}

    public static List<Choice> choices() {
        return List.of();
    }
}
