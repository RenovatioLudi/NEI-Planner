package com.gtnhplanner.compat.mc;

import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;

/** 1.7.10's item: one object per modern item, so {@code ==} compares them as it did there. */
public final class Item {

    private static final Map<net.minecraft.world.item.Item, Item> ITEMS = new IdentityHashMap<>();
    public static final Registry itemRegistry = new Registry();

    private final net.minecraft.world.item.Item vanilla;

    private Item(final net.minecraft.world.item.Item vanilla) {
        this.vanilla = vanilla;
    }

    public static synchronized Item of(final net.minecraft.world.item.Item vanilla) {
        return ITEMS.computeIfAbsent(vanilla, Item::new);
    }

    public net.minecraft.world.item.Item vanilla() {
        return vanilla;
    }

    public static final class Registry {

        public String getNameForObject(final Object item) {
            return item instanceof final Item i ? BuiltInRegistries.ITEM.getKey(i.vanilla)
                .toString() : null;
        }

        public java.util.Set<String> getKeys() {
            final java.util.Set<String> names = new java.util.LinkedHashSet<>();
            for (final net.minecraft.world.item.Item item : BuiltInRegistries.ITEM) names.add(
                BuiltInRegistries.ITEM.getKey(item)
                    .toString());
            return names;
        }

        public Object getObject(final String name) {
            final ResourceLocation loc;
            try {
                loc = new ResourceLocation(name);
            } catch (final RuntimeException e) {
                return null;
            }
            return BuiltInRegistries.ITEM.getOptional(loc.id())
                .map(Item::of)
                .orElse(null);
        }
    }
}
