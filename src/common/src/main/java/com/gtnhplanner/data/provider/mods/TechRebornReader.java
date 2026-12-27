package com.gtnhplanner.data.provider.mods;

import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import net.minecraft.world.level.material.Fluids;

import com.gtnhplanner.api.RecipePropertyAPI;
import com.gtnhplanner.compat.jei.ModRecipeHandler;
import com.gtnhplanner.compat.mc.Fluid;
import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.Item;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.nei.PositionedStack;
import com.gtnhplanner.compat.nei.RecipeCatalysts;
import com.gtnhplanner.data.MachineProfile;
import com.gtnhplanner.data.MachineProfileRegistry;
import com.gtnhplanner.data.SettingDef;
import com.gtnhplanner.data.effect.EffectResult;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.flowchart.Port;
import com.gtnhplanner.power.Energy;
import com.gtnhplanner.ui.card.CardDefaults;

/**
 * Tech Reborn: the official Fabric builds and the unofficial Forge 1.20.1 port. Its unit E is shown as FE (the Forge
 * port passes it through one to one). Recipes are read through Reflect: 1.20.1 has getTime and getPower, later builds
 * records with time() and power().
 */
public final class TechRebornReader extends ModReader {

    private static final String MACHINE = "techreborn:machine", ROLLING = "techreborn:rolling_machine",
        IRON = "techreborn:iron_alloy_furnace", SCRAPBOX = "techreborn:scrapboxinator",
        FUSION = "techreborn:fusion_reactor", GENERATOR = "techreborn:generator";

    private static final String OVERCLOCKERS = "tr_overclockers", COIL = "tr_coil";

    /** A machine's upgrade slots. */
    private static final int SLOTS = 4;

    /** Droplets to the millibucket: the mod counts fluids in 81000ths of a bucket on every loader. */
    private static final double DROPLETS = 81;

    /** The recycler has no JEI page. Gas turbines are gas_turbine on TechRebornJEI 1.20.1, gas_generator after. */
    private static final Set<String> UIDS = Set.of(
        "techreborn:alloy_smelter",
        "techreborn:assembling_machine",
        "techreborn:blast_furnace",
        "techreborn:centrifuge",
        "techreborn:chemical_reactor",
        "techreborn:compressor",
        "techreborn:distillation_tower",
        "techreborn:extractor",
        "techreborn:grinder",
        "techreborn:implosion_compressor",
        "techreborn:industrial_electrolyzer",
        "techreborn:industrial_grinder",
        "techreborn:industrial_sawmill",
        "techreborn:fluid_replicator",
        "techreborn:fusion_reactor",
        "techreborn:rolling_machine",
        "techreborn:scrapbox",
        "techreborn:solid_canning_machine",
        "techreborn:vacuum_freezer",
        "techreborn:wire_mill",
        "techreborn:thermal_generator",
        "techreborn:gas_generator",
        "techreborn:gas_turbine",
        "techreborn:diesel_generator",
        "techreborn:semi_fluid_generator",
        "techreborn:plasma_generator");

    @Override
    public boolean takes(final String uid) {
        return UIDS.contains(uid);
    }

    @Override
    public void register() {
        add(MACHINE, true);
        add(ROLLING, true);
        add(IRON, false);
        add(SCRAPBOX, false);
        add(GENERATOR, false);
        MachineProfileRegistry.register(
            profile(FUSION, "Tech Reborn", Energy.Unit.FE).setting(
                SettingDef.intDef(
                    COIL,
                    0,
                    0,
                    (int) config("fusionControlComputerMaxCoilSize", 50),
                    (v, c) -> v > 0 ? "C" + v : null))
                .build());
    }

    private static void add(final String id, final boolean upgrades) {
        final MachineProfile.Builder profile = profile(id, "Tech Reborn", Energy.Unit.FE);
        if (upgrades)
            profile.setting(SettingDef.intDef(OVERCLOCKERS, 0, 0, SLOTS, (v, c) -> v > 0 ? "OC" + v : null));
        MachineProfileRegistry.register(profile.build());
    }

    /** JEI lists the Scrap Box itself first among what runs its recipes, and it is not a machine. */
    @Override
    public boolean runs(final String uid, final ItemStack catalyst) {
        return !"techreborn:scrap_box".equals(Item.itemRegistry.getNameForObject(catalyst.getItem()));
    }

    /** JEI lists the Iron Alloy Furnace first in some builds; a new card belongs on the electric Alloy Smelter. */
    @Override
    public int rank(final String uid, final ItemStack catalyst) {
        return "techreborn:iron_alloy_furnace".equals(Item.itemRegistry.getNameForObject(catalyst.getItem())) ? 1 : 0;
    }

    @Override
    public Numbers read(final Node node, final ModRecipeHandler<?> page, final int number) {
        final Object recipe = page.raw(number);
        final String uid = page.uid();
        if (uid.endsWith("_generator") || uid.endsWith("_turbine")) return generator(node, recipe, uid);

        fluids(node, recipe, uid.equals("techreborn:fluid_replicator"));
        // After fluids(), which takes JEI's own fluid slots off.
        cells(node.inputs);
        cells(node.outputs);
        final int time = (int) number(recipe, "getTime", "time");
        final double power = number(recipe, "getPower", "power");

        if (uid.equals("techreborn:fusion_reactor")) return fusion(node, recipe, time, power);
        if (uid.equals("techreborn:scrapbox")) {
            // The Scrapboxinator picks one of all these recipes, each as likely as the next.
            final int recipes = page.all()
                .size();
            if (recipes > 1) for (final Port<?> port : node.outputs) port.setChance(1f / recipes);
            return new Numbers(SCRAPBOX, time, power, 0, Energy.Unit.FE);
        }
        if (uid.equals("techreborn:rolling_machine")) return new Numbers(ROLLING, time, power, 0, Energy.Unit.FE);
        // The Iron Alloy Furnace takes the alloy smelter's recipes and burns furnace fuel.
        if (uid.equals("techreborn:alloy_smelter") && onIronFurnace(node, page))
            return new Numbers(IRON, time, 0, 0, Energy.Unit.FE);
        return new Numbers(MACHINE, time, power, 0, Energy.Unit.FE);
    }

    @Override
    public EffectResult effect(final Numbers numbers, final Map<String, Object> settings) {
        final int base = ticks(numbers, settings);
        // Fusion and generator numbers are final as read.
        if (base <= 0 || numbers.profile()
            .equals(FUSION)
            || numbers.profile()
                .equals(GENERATOR))
            return super.effect(numbers, settings);
        if (numbers.profile()
            .equals(IRON))
            return new EffectResult(0, 0, 1).exact(Math.max(1, (int) (base / config("cookingScale", 1.25))), 0);

        final int overclockers = Math.max(0, Math.min(SLOTS, MachineProfile.getInt(settings, OVERCLOCKERS, 0)));
        double speed = 0, power = 1;
        for (int i = 0; i < overclockers; i++) {
            speed = Math.min(speed + config("overclockerSpeed", 0.25), 0.99);
            power *= 1 + config("overclockerPower", 0.75);
        }
        final int work = Math.max((int) (base * (1 - speed)), 1);
        final long draw = (long) (numbers.energy() * power);
        // The crafter spends one more tick, drawing nothing, to hand the product over. The rolling machine does not.
        final int period = numbers.profile()
            .equals(ROLLING) ? work : work + 1;
        return new EffectResult(0, 0, 1).exact(period, (double) draw * work / period);
    }

    /** Positive power is made, and grows with the coil; negative is drawn, at any size. */
    private static Numbers fusion(final Node node, final Object recipe, final int time, final double power) {
        final int size = Math.max(
            MachineProfile.getInt(node.machineConfig.settings, COIL, 0),
            (int) number(recipe, "getMinSize", "minSize"));
        final double grown = Math.max(Math.round(0.5 * Math.pow(size - 5, 1.8) * 100) / 100.0, 1);
        // One tick between crafts to hand the product over. The start energy is paid once, so it is left out.
        final int period = time > 0 ? time + 1 : 0;
        final double share = period > 0 ? (double) time / period : 1;
        return new Numbers(
            FUSION,
            period,
            power < 0 ? -power * share : 0,
            power > 0 ? power * grown * share : 0,
            Energy.Unit.FE);
    }

    /** A generator's page is a fluid and its energy a millibucket; the card's craft burns one bucket. */
    private static Numbers generator(final Node node, final Object recipe, final String uid) {
        final double bucket = number(recipe, "energyPerMb", "power") * FluidStack.BUCKET;
        final double rate = switch (uid) {
            case "techreborn:thermal_generator" -> config("thermalGeneratorEnergyPerTick", 16);
            case "techreborn:diesel_generator" -> config("dieselGeneratorEnergyPerTick", 20);
            case "techreborn:semi_fluid_generator" -> config("semiFluidGeneratorEnergyPerTick", 8);
            case "techreborn:plasma_generator" -> config("plasmaGeneratorEnergyPerTick", 400);
            default -> config("gasTurbineEnergyPerTick", 16);
        };
        if (Reflect.get(recipe, "fluid") instanceof final net.minecraft.world.level.material.Fluid fluid) {
            node.inputs.removeIf(p -> p.getType() == RecipePropertyAPI.FLUID);
            add(node.inputs, fluid, FluidStack.BUCKET);
        }
        final int ticks = bucket > 0 && rate > 0 ? (int) Math.max(1, Math.round(bucket / rate)) : 0;
        return new Numbers(GENERATOR, ticks, 0, ticks > 0 ? bucket / ticks : 0, Energy.Unit.FE);
    }

    /**
     * The card's fluids from the recipe itself. JEI's slots are wrong in places: the Forge port adds a fluid slot beside
     * every filled cell, counting it twice, and shows the replicator's product as an input.
     */
    private static void fluids(final Node node, final Object recipe, final boolean made) {
        final Object held = first(recipe, "getFluidInstance", "fluid");
        double amount = 0;
        net.minecraft.world.level.material.Fluid fluid = null;
        if (held != null) {
            if (first(held, "getFluid", "fluid") instanceof final net.minecraft.world.level.material.Fluid f) fluid = f;
            amount = Reflect.number(Reflect.get(held, "getAmount"), "getRawValue", 0) / DROPLETS;
            // A fluid recipe that cannot be read keeps JEI's slots.
            if (fluid == null || amount <= 0) return;
        }
        node.inputs.removeIf(p -> p.getType() == RecipePropertyAPI.FLUID);
        node.outputs.removeIf(p -> p.getType() == RecipePropertyAPI.FLUID);
        if (fluid != null) add(made ? node.outputs : node.inputs, fluid, amount);
    }

    private static void add(final java.util.List<Port<?>> ports, final net.minecraft.world.level.material.Fluid fluid,
        final double millibuckets) {
        if (fluid == Fluids.EMPTY) return;
        final Port<FluidStack> port = new Port<>(
            RecipePropertyAPI.FLUID,
            new FluidStack(Fluid.of(fluid), (int) Math.max(1, Math.round(millibuckets))),
            1f);
        if (millibuckets != Math.rint(millibuckets)) port.setExactAmount(millibuckets);
        ports.add(port);
    }

    /**
     * Filled cells on 1.20.1 and 1.21.1 are one item with the fluid in its data. Each is shown as its fluid and an empty
     * cell, so that it wires to whatever makes or takes that fluid. From 26.1 a filled cell is an item of its own and
     * stays as it is.
     */
    private static void cells(final java.util.List<Port<?>> ports) {
        for (int i = 0; i < ports.size(); i++) {
            final Port<?> port = ports.get(i);
            if (!(port.getValue() instanceof final ItemStack stack)
                || !"techreborn:cell".equals(Item.itemRegistry.getNameForObject(stack.getItem()))) continue;
            final net.minecraft.world.item.ItemStack cell = stack.vanilla();
            final net.minecraft.world.level.material.Fluid fluid = content(cell);
            if (fluid == null) continue;
            // A fresh stack for every empty cell, so that those the recipe lists and these fold together.
            ports.set(
                i,
                new Port<>(
                    RecipePropertyAPI.ITEM,
                    ItemStack.of(new net.minecraft.world.item.ItemStack(cell.getItem()), port.getAmount()),
                    port.getChance()));
            if (fluid == Fluids.EMPTY) continue;
            add(ports, fluid, (double) port.getAmount() * FluidStack.BUCKET);
            final Port<?> poured = ports.remove(ports.size() - 1);
            poured.setChance(port.getChance());
            ports.add(i++, poured);
        }
    }

    /** What a cell holds, as the mod's cell item says; null when it cannot say. */
    private static net.minecraft.world.level.material.Fluid content(final net.minecraft.world.item.ItemStack cell) {
        try {
            final Object item = cell.getItem();
            final var method = item.getClass()
                .getMethod("getFluid", net.minecraft.world.item.ItemStack.class);
            method.setAccessible(true);
            return method.invoke(item, cell) instanceof final net.minecraft.world.level.material.Fluid f ? f : null;
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** Whether the card's chosen machine is the Iron Alloy Furnace. */
    private static boolean onIronFurnace(final Node node, final ModRecipeHandler<?> page) {
        for (final PositionedStack s : RecipeCatalysts.getRecipeCatalysts(page)) {
            if (s != null && s.item != null && CardDefaults.matches(s.item, node.machineName))
                return "techreborn:iron_alloy_furnace".equals(Item.itemRegistry.getNameForObject(s.item.getItem()));
        }
        return false;
    }

    /** The member under its 1.20.1 name, else its later one. */
    private static Object first(final Object target, final String old, final String now) {
        final Object value = Reflect.get(target, old);
        return value != null ? value : Reflect.get(target, now);
    }

    private static double number(final Object target, final String old, final String now) {
        return first(target, old, now) instanceof final Number n ? n.doubleValue() : 0;
    }

    /** A TechRebornConfig value: a plain static field up to 26.1, a supplier from 26.2. */
    private static double config(final String field, final double fallback) {
        try {
            Object value = Class
                .forName("techreborn.config.TechRebornConfig", false, TechRebornReader.class.getClassLoader())
                .getField(field)
                .get(null);
            if (value instanceof final Supplier<?> supplier) value = supplier.get();
            return value instanceof final Number n ? n.doubleValue() : fallback;
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            return fallback;
        }
    }
}
