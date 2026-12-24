package com.gtnhplanner.compat.mc;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

import net.minecraft.core.registries.BuiltInRegistries;

/** The ore dictionary is the common item tags now ({@code c:ingots/iron}, Forge's {@code forge:} before 1.20.5). */
public final class OreDictionary {

    public static final int WILDCARD_VALUE = 32767;
    private static final Map<String, Integer> IDS = new HashMap<>();
    /** {@code c:ingots/iron}, and as Fabric names it on 1.20.1, {@code c:iron_ingots}. */
    private static final Pattern MATERIAL = Pattern.compile(
        "(?!c:glass_blocks/cheap$)(c|forge):((\\w+_)?(ingots|nuggets|dusts|plates|gems|rods|gears|wires|ores|dyes|foils|screws|bolts|rings|springs"
            + "|rotors|lenses)|storage_blocks|raw_materials|glass_blocks|glass_panes|crops|seeds)/.+"
            + "|c:(diamonds|emeralds|lapis|quartz|raw_\\w+_blocks"
            + "|(?!raw_ores$)\\w+_(ingots|nuggets|dyes|ores|dusts|plates|gems|rods|gears))");

    private OreDictionary() {}

    public static int[] getOreIDs(final ItemStack stack) {
        return BuiltInRegistries.ITEM.wrapAsHolder(
            stack.getItem()
                .vanilla())
            .tags()
            .map(
                tag -> tag.location()
                    .toString())
            // Only the material tags, as ore names were: never a whole group such as "ingots", nor one by colour,
            // kind of tool or effect ("dyed/red", "ores_in_ground/stone").
            .filter(
                name -> MATERIAL.matcher(name)
                    .matches())
            .mapToInt(name -> IDS.computeIfAbsent(name, n -> IDS.size()))
            .toArray();
    }
}
