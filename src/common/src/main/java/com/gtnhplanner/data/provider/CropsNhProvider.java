package com.gtnhplanner.data.provider;

import java.util.List;

import javax.annotation.Nullable;

import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.nei.RecipeHandlerRef;

/** CropsNH's crops; the mod is not on these versions. */
public final class CropsNhProvider {

    private CropsNhProvider() {}

    public record Choice(RecipeHandlerRef ref, String id, String name, int tier, @Nullable ItemStack icon,
        List<String> drops) {}

    public static List<Choice> choices() {
        return List.of();
    }
}
