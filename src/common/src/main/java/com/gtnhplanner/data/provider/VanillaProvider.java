package com.gtnhplanner.data.provider;

import java.util.HashMap;
import java.util.Map;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.gtnhplanner.api.RecipePropertyAPI;
import com.gtnhplanner.data.MachineProfile;
import com.gtnhplanner.data.MachineProfileRegistry;
import com.gtnhplanner.data.Settings;
import com.gtnhplanner.data.effect.Effects;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.properties.PropertyProvider;
import com.gtnhplanner.data.properties.RecipeProperty;

import com.gtnhplanner.compat.jei.FurnaceRecipeHandler;
import com.gtnhplanner.compat.nei.IRecipeHandler;

public class VanillaProvider implements PropertyProvider {

    @Override
    public void register() {
        RecipePropertyAPI.registerExtractor(FurnaceRecipeHandler.class, this);
        MachineProfileRegistry.register(
            MachineProfile.builder("minecraft", "Default")
                .setting(Settings.MACHINES.def())
                .setting(Settings.TICK_MODIFIER.def())
                .effect(
                    Effects.durationFromHandler()
                        .applyParallelism())
                .build());
    }

    @Override
    @Nullable
    public String getProfileId(final IRecipeHandler handler, final int recipeIndex) {
        return handler instanceof FurnaceRecipeHandler ? MachineProfileRegistry.defaultId() : null;
    }

    @Override
    public boolean canCraft(final IRecipeHandler handler, final int recipeIndex) {
        return handler instanceof FurnaceRecipeHandler;
    }

    @Override
    @Nonnull
    public Map<RecipeProperty<?>, Object> extract(final Node node, final IRecipeHandler handler,
        final int recipeIndex) {
        final Map<RecipeProperty<?>, Object> props = new HashMap<>(
            PropertyProvider.super.extract(node, handler, recipeIndex));
        // The furnace's own time for this recipe: 200 ticks smelting, 100 blasting and smoking, 400 in a brewing stand.
        if (handler instanceof final FurnaceRecipeHandler<?> furnace)
            props.put(RecipePropertyAPI.DURATION_TICKS, furnace.cookingTicks(recipeIndex));
        NtmProvider.onFurnace(node, handler);
        GtceuProvider.onFurnace(node, handler, props);
        return props;
    }
}
