package com.gtnhplanner.compat.gtceu;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

import com.gtnhplanner.machines.gtceu.GtceuMachines;

/**
 * What the planner reads from GregTech CEu Modern: its recipes, its machine blocks and its heating coils. All by
 * reflection, so the planner builds and runs without it.
 */
public final class GtceuGame {

    private GtceuGame() {}

    private static final String ROOT = "com.gregtechceu.gtceu.";
    private static final String RECIPE = ROOT + "api.recipe.GTRecipe";

    private static final boolean LOADED = type(RECIPE) != null;

    public static boolean loaded() {
        return LOADED;
    }

    /** Whether a viewer category's recipes are GregTech CEu's own objects (every addon's too). */
    public static boolean isRecipe(final Class<?> recipeClass) {
        return LOADED && recipeClass != null && RECIPE.equals(recipeClass.getName());
    }

    /**
     * @param kind which recipe modifiers it runs
     * @param tier the block's tier (a multiblock controller's own, which only a fusion reactor runs at)
     */
    public record MachineInfo(GtceuMachines.Kind kind, int tier) {}

    /** A machine block's kind and tier; null when it is not a GregTech CEu machine. */
    public static MachineInfo machine(final ItemStack stack) {
        if (!LOADED || stack == null || !(stack.getItem() instanceof final BlockItem item)) return null;
        final Block block = item.getBlock();
        final Class<?> machineBlock = type(ROOT + "api.block.MetaMachineBlock");
        if (machineBlock == null || !machineBlock.isInstance(block)) return null;
        final Object definition = get(block, "definition");
        final Object id = get(definition, "getId");
        if (id == null) return null;
        final String full = id.toString();
        final String path = full.substring(full.indexOf(':') + 1);
        final int tier = number(get(definition, "getTier"), 0).intValue();
        final Class<?> multiblock = type(ROOT + "api.machine.MultiblockMachineDefinition");
        if (multiblock != null && multiblock.isInstance(definition))
            return new MachineInfo(GtceuMachines.multiblock(path), tier);
        final GtceuMachines.Kind kind = path.startsWith("lp_steam_") ? GtceuMachines.Kind.STEAM_LOW
            : path.startsWith("hp_steam_") ? GtceuMachines.Kind.STEAM_HIGH : GtceuMachines.Kind.SINGLE;
        return new MachineInfo(kind, tier);
    }

    /** A heating coil: its block, the temperature, and the numbers the multi smelter, cracker and pyrolyse oven use. */
    public record CoilInfo(ItemStack stack, int heat, int level, int discount, int tier) {}

    private static List<CoilInfo> coils;

    /** Every registered heating coil, coldest first. */
    public static List<CoilInfo> coils() {
        if (coils != null) return coils;
        final List<CoilInfo> out = new ArrayList<>();
        final Object registry = getStatic(type(ROOT + "api.GTCEuAPI"), "HEATING_COILS");
        if (registry instanceof final Map<?, ?> map) {
            for (final Map.Entry<?, ?> e : map.entrySet()) {
                final Object type = e.getKey();
                if (!(e.getValue() instanceof final Supplier<?> supplier)
                    || !(supplier.get() instanceof final Block block)) continue;
                out.add(
                    new CoilInfo(
                        new ItemStack(block),
                        number(get(type, "getCoilTemperature"), 0).intValue(),
                        number(get(type, "getLevel"), 1).intValue(),
                        number(get(type, "getEnergyDiscount"), 1).intValue(),
                        number(get(type, "getTier"), 0).intValue()));
            }
        }
        out.sort(Comparator.comparingInt(CoilInfo::heat));
        // Not cached while empty: the coils register with the blocks, maybe after the first look.
        if (!out.isEmpty()) coils = out;
        return out;
    }

    /** The hottest coil at or below {@code heat}; null when there is none. */
    public static CoilInfo coil(final int heat) {
        CoilInfo best = null;
        for (final CoilInfo c : coils()) if (c.heat() <= heat) best = c;
        return best;
    }

    /**
     * One entry of a recipe: an item ingredient or a fluid's choices, its chance out of {@code max} (0 when it is not
     * consumed) and what each overclock adds to it.
     */
    public record Content(Ingredient item, List<Fluid> fluids, int chance, int max, int boost) {}

    public record Read(GtceuMachines.Recipe recipe, List<Content> inputs, List<Content> outputs) {}

    public static Read read(final Object raw) {
        long voltage = 0, amperage = 1;
        Object eut = get(raw, "getInputEUt");
        if (eut == null) eut = callStatic(type(ROOT + "api.recipe.RecipeHelper"), "getInputEUt", raw);
        if (eut instanceof final Number n) voltage = n.longValue();
        else if (eut != null) {
            voltage = number(get(eut, "voltage"), 0).longValue();
            amperage = number(get(eut, "amperage"), 1).longValue();
        }
        int heat = 0;
        boolean cwu = false;
        long startEu = 0;
        //#if <=1.21.1
        if (get(raw, "data") instanceof final net.minecraft.nbt.CompoundTag data) {
            heat = data.getInt("ebf_temp");
            cwu = data.getBoolean("duration_is_total_cwu");
            startEu = data.getLong("eu_to_start");
        }
        //#endif
        final GtceuMachines.Recipe recipe = new GtceuMachines.Recipe(
            voltage,
            amperage,
            number(get(raw, "duration"), 1).intValue(),
            heat,
            cwu,
            startEu);
        return new Read(recipe, contents(get(raw, "inputs")), contents(get(raw, "outputs")));
    }

    private static List<Content> contents(final Object byCapability) {
        final List<Content> out = new ArrayList<>();
        if (!(byCapability instanceof final Map<?, ?> map)) return out;
        for (final Object list : map.values()) {
            if (!(list instanceof final List<?> entries)) continue;
            for (final Object entry : entries) {
                final Object content = get(entry, "content");
                Ingredient item = null;
                final List<Fluid> fluids = new ArrayList<>();
                if (content instanceof final Ingredient ingredient) item = ingredient;
                else if (get(content, "ingredient") instanceof final Ingredient unwrapped) item = unwrapped;
                else {
                    Object stacks = get(content, "getStacks");
                    if (stacks == null) stacks = get(content, "getFluids");
                    if (stacks != null && stacks.getClass()
                        .isArray()) {
                        for (int i = 0; i < Array.getLength(stacks); i++) {
                            if (get(Array.get(stacks, i), "getFluid") instanceof final Fluid fluid) fluids.add(fluid);
                        }
                    }
                }
                if (item == null && fluids.isEmpty()) continue;
                out.add(
                    new Content(
                        item,
                        fluids,
                        number(get(entry, "chance"), 10_000).intValue(),
                        number(get(entry, "maxChance"), 10_000).intValue(),
                        number(get(entry, "tierChanceBoost"), 0).intValue()));
            }
        }
        return out;
    }

    static Class<?> type(final String name) {
        try {
            return Class.forName(name, false, GtceuGame.class.getClassLoader());
        } catch (final ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    /** A public method with no arguments of that name, else a public field; null when neither. */
    static Object get(final Object on, final String name) {
        if (on == null) return null;
        try {
            for (final Method m : on.getClass()
                .getMethods()) if (m.getName()
                    .equals(name) && m.getParameterCount() == 0) return m.invoke(on);
            for (final Field f : on.getClass()
                .getFields()) if (f.getName()
                    .equals(name)) return f.get(on);
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return null;
        }
        return null;
    }

    private static Object getStatic(final Class<?> on, final String name) {
        if (on == null) return null;
        try {
            return on.getField(name)
                .get(null);
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static Object callStatic(final Class<?> on, final String name, final Object argument) {
        if (on == null) return null;
        try {
            for (final Method m : on.getMethods()) if (m.getName()
                .equals(name) && m.getParameterCount() == 1
                && m.getParameterTypes()[0].isInstance(argument)) return m.invoke(null, argument);
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return null;
        }
        return null;
    }

    private static Number number(final Object value, final Number otherwise) {
        return value instanceof final Number n ? n : otherwise;
    }
}
