package com.gtnhplanner.compat.mc;

import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;

/** 1.7.10's fluid: one object per modern fluid, named by its registry id. */
public final class Fluid {

    private static final Map<net.minecraft.world.level.material.Fluid, Fluid> FLUIDS = new IdentityHashMap<>();

    private final net.minecraft.world.level.material.Fluid vanilla;

    private Fluid(final net.minecraft.world.level.material.Fluid vanilla) {
        this.vanilla = vanilla;
    }

    public static synchronized Fluid of(final net.minecraft.world.level.material.Fluid vanilla) {
        return FLUIDS.computeIfAbsent(vanilla, Fluid::new);
    }

    public net.minecraft.world.level.material.Fluid vanilla() {
        return vanilla;
    }

    public String getName() {
        return BuiltInRegistries.FLUID.getKey(vanilla)
            .toString();
    }

    public String getLocalizedName() {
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
        return StatCollector.translateToLocal("fluid_type." + name.replace(':', '.'));
    }
}
