package com.gtnhplanner.compat.mc;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;

import com.gtnhplanner.compat.jei.JeiIngredients;

/**
 * 1.7.10's fluid: one object per modern fluid, named by its registry id. Another mod's JEI ingredient (a Mekanism
 * chemical) is one too, named as {@link JeiIngredients} names it, with no game fluid behind it.
 */
public final class Fluid {

    private static final Map<net.minecraft.world.level.material.Fluid, Fluid> FLUIDS = new IdentityHashMap<>();

    /** How the name of another mod's ingredient begins. */
    public static final String OTHER = "jei:";
    private static final Map<String, Fluid> INGREDIENTS = new HashMap<>();

    private final net.minecraft.world.level.material.Fluid vanilla;
    /** The name of another mod's ingredient; null for a game fluid. */
    private final String ingredient;

    private Fluid(final net.minecraft.world.level.material.Fluid vanilla) {
        this(vanilla, null);
    }

    private Fluid(final net.minecraft.world.level.material.Fluid vanilla, final String ingredient) {
        this.vanilla = vanilla;
        this.ingredient = ingredient;
    }

    public static synchronized Fluid of(final net.minecraft.world.level.material.Fluid vanilla) {
        return FLUIDS.computeIfAbsent(vanilla, Fluid::new);
    }

    /** The one for another mod's ingredient of this name, which begins with {@link #OTHER}. */
    public static synchronized Fluid other(final String name) {
        return INGREDIENTS.computeIfAbsent(name, n -> new Fluid(net.minecraft.world.level.material.Fluids.EMPTY, n));
    }

    /** Whether this is another mod's ingredient; {@link #vanilla()} is then the empty fluid. */
    public boolean isIngredient() {
        return ingredient != null;
    }

    public net.minecraft.world.level.material.Fluid vanilla() {
        return vanilla;
    }

    public String getName() {
        if (ingredient != null) return ingredient;
        return BuiltInRegistries.FLUID.getKey(vanilla)
            .toString();
    }

    public String getLocalizedName() {
        if (ingredient != null) return JeiIngredients.displayName(ingredient);
        final net.minecraft.world.level.block.Block block = vanilla.defaultFluidState()
            .createLegacyBlock()
            .getBlock();
        if (block != net.minecraft.world.level.block.Blocks.AIR) return block.getName()
            .getString();
        final String name = getName();
        // NTM's fluids have no block: Continuum keeps their names under hbmfluid, NEXT under block.
        final String path = name.substring(name.indexOf(':') + 1);
        if (name.startsWith("hbm:")) for (final String key : new String[] { "hbmfluid." + path, "block.hbm." + path })
            if (StatCollector.canTranslate(key)) return StatCollector.translateToLocal(key);
        final String key = "fluid_type." + name.replace(':', '.');
        if (StatCollector.canTranslate(key)) return StatCollector.translateToLocal(key);
        final String shown = JeiIngredients.fluidName(vanilla);
        return shown == null ? StatCollector.translateToLocal(key) : shown;
    }
}
