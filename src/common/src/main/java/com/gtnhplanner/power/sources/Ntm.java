package com.gtnhplanner.power.sources;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.gtnhplanner.power.Numbers;
import com.gtnhplanner.power.PowerGroup;
import com.gtnhplanner.power.PowerModel;
import com.gtnhplanner.power.PowerModel.Flow;
import com.gtnhplanner.power.PowerModel.Stat;
import com.gtnhplanner.power.PowerSetting;
import com.gtnhplanner.power.PowerSetting.Condition;
import com.gtnhplanner.power.PowerSetting.Option;
import com.gtnhplanner.power.PowerSource;
import com.gtnhplanner.power.SettingsReader;

/**
 * HBM's Nuclear Tech Mod generators as power cards: one card is one machine, its numbers are the mod's defaults and its
 * power is in HE/t. The formulas come from the mod's own source; file and line for each are in
 * {@code notes/stage5-ntm-power.md}. A flow's name is the game's id, {@code fluid:...} or {@code item:...}. Kept free of
 * Minecraft classes so {@code tools/unit.sh} can test the numbers.
 */
public final class Ntm {

    /** Every NTM card's source id starts with this: it marks a card whose power is HE. */
    public static final String PREFIX = "ntm_";

    public static boolean is(final String sourceId) {
        return sourceId != null && sourceId.startsWith(PREFIX);
    }

    private enum Grade {
        LOW,
        MEDIUM,
        HIGH,
        AERO,
        GAS,
        NONE
    }

    /** A fluid fuel: its flammable energy and, when an engine takes it, its combustion grade and energy, per bucket. */
    private record Fuel(String key, String name, long flam, Grade grade, long comb) {}

    private static final List<Fuel> FUELS = List.of(
        fuel("hydrogen", "Liquid Hydrogen", 5000, Grade.HIGH, 10_000),
        fuel("deuterium", "Deuterium", 5000, Grade.HIGH, 10_000),
        fuel("tritium", "Tritium", 5000, Grade.HIGH, 10_000),
        fuel("oil", "Crude Oil", 25_000),
        fuel("oil_ds", "Desulfurized Crude Oil", 50_000),
        fuel("crackoil", "Cracked Oil", 31_200),
        fuel("crackoil_ds", "Desulfurized Cracked Oil", 62_500),
        fuel("oil_coker", "Coker Oil", 31_200),
        fuel("heavyoil", "Heavy Oil", 55_000, Grade.LOW, 68_700),
        fuel("heavyoil_vacuum", "Vacuum Heavy Oil", 187_000, Grade.LOW, 234_000),
        fuel("smear", "Industrial Oil", 82_500, Grade.LOW, 103_000),
        fuel("heatingoil", "Heating Oil", 391_000, Grade.LOW, 489_000),
        fuel("heatingoil_vacuum", "Heavy Heating Oil", 1_310_000, Grade.LOW, 1_640_000),
        fuel("reclaimed", "Reclaimed Industrial Oil", 113_000, Grade.LOW, 141_000),
        fuel("petroil", "Petroil", 130_000, Grade.MEDIUM, 195_000),
        fuel("petroil_leaded", "Leaded Petroil", 195_000, Grade.MEDIUM, 293_000),
        fuel("naphtha", "Naphtha", 110_000, Grade.MEDIUM, 165_000),
        fuel("naphtha_crack", "Cracked Naphtha", 85_900, Grade.MEDIUM, 128_000),
        fuel("naphtha_coker", "Coker Naphtha", 125_000, Grade.MEDIUM, 187_000),
        fuel("naphtha_ds", "Desulfurized Naphtha", 220_000, Grade.MEDIUM, 330_000),
        fuel("diesel", "Diesel", 550_000, Grade.HIGH, 1_370_000),
        fuel("diesel_crack", "Cracked Diesel", 515_000, Grade.HIGH, 1_280_000),
        fuel("diesel_reform", "High-Cetane Diesel", 1_370_000, Grade.HIGH, 3_430_000),
        fuel("diesel_crack_reform", "High-Cetane Cracked Diesel", 1_280_000, Grade.HIGH, 3_210_000),
        fuel("lightoil", "Light Oil", 1_460_000, Grade.MEDIUM, 2_200_000),
        fuel("lightoil_crack", "Cracked Light Oil", 916_000, Grade.MEDIUM, 1_370_000),
        fuel("lightoil_vacuum", "Vacuum Light Oil", 3_000_000, Grade.MEDIUM, 4_500_000),
        fuel("lightoil_ds", "Desulfurized Light Oil", 2_930_000, Grade.MEDIUM, 4_400_000),
        fuel("kerosene", "Kerosene", 2_560_000, Grade.AERO, 3_850_000),
        fuel("kerosene_reform", "Jet Fuel", 6_400_000, Grade.AERO, 9_600_000),
        fuel("gas", "Natural Gas", 50_000, Grade.GAS, 75_000),
        fuel("petroleum", "Petroleum Gas", 1_650_000, Grade.GAS, 2_470_000),
        fuel("biogas", "Biogas", 62_500, Grade.GAS, 78_100),
        fuel("gas_coker", "Coker Gas", 62_500, Grade.GAS, 93_700),
        fuel("syngas", "Syngas", 1_650_000, Grade.GAS, 2_060_000),
        fuel("oxyhydrogen", "Oxyhydrogen", 5000, Grade.GAS, 15_000),
        fuel("reformgas", "Reformate Gas", 10_500_000, Grade.GAS, 15_700_000),
        fuel("lpg", "LPG", 1_810_000, Grade.HIGH, 4_530_000),
        fuel("biofuel", "Biofuel", 500_000, Grade.HIGH, 1_250_000),
        fuel("ethanol", "Ethanol", 275_000, Grade.HIGH, 687_000),
        fuel("gasoline", "Gasoline", 605_000, Grade.HIGH, 1_510_000),
        fuel("gasoline_leaded", "Leaded Gasoline", 907_000, Grade.HIGH, 2_260_000),
        fuel("coalgas", "Coal Gasoline", 6_350_000, Grade.MEDIUM, 9_520_000),
        fuel("coalgas_leaded", "Leaded Coal Gasoline", 9_520_000, Grade.MEDIUM, 14_200_000),
        fuel("reformate", "Reformate", 2_400_000, Grade.HIGH, 6_000_000),
        fuel("xylene", "BTX", 3_150_000, Grade.HIGH, 7_870_000),
        fuel("nitan", "NITAN 100 Octane Super Fuel", 64_000_000, Grade.HIGH, 160_000_000),
        fuel("balefire", "BF Rocket Fuel", 256_000_000, Grade.HIGH, 640_000_000),
        fuel("coaloil", "Coal Oil", 1_100_000),
        fuel("unsaturateds", "Unsaturated Hydrocarbons", 3_660_000),
        fuel("aromatics", "Aromatic Hydrocarbons", 458_000),
        fuel("woodoil", "Wood Oil", 110_000),
        fuel("coalcreosote", "Coal Tar Creosote", 250_000),
        fuel("sourgas", "Sour Gas", 250_000),
        fuel("radiosolvent", "High-Performance Solvent", 150_000),
        fuel("solvent", "Solvent", 100_000),
        fuel("fishoil", "Fish Oil", 75_000),
        fuel("sunfloweroil", "Sunflower Seed Oil", 50_000),
        fuel("redmud", "Red Mud", 1000),
        fuel("flue", "Flue Gas", 25_000));

    /** The fluids a flare stack burns as gas (a fifth of the energy) rather than liquid (a tenth). */
    private static final List<String> GASES = List.of("deuterium", "tritium", "gas", "petroleum", "biogas", "hydrogen",
        "unsaturateds", "syngas", "oxyhydrogen", "sourgas", "reformgas", "gas_coker", "flue");

    /**
     * A fuel burned from a slot: its furnace time, the heaters' time and heat factors for its class, and the wood
     * burner's time factor (logs 4, planks 2).
     */
    private record Solid(String key, String name, String id, int burn, double time, double heat, int wood) {}

    private static final List<Solid> SOLIDS = List.of(
        new Solid("coal", "Coal", "minecraft:coal", 1600, 1.25, 2, 1),
        new Solid("charcoal", "Charcoal", "minecraft:charcoal", 1600, 1, 1, 1),
        new Solid("coal_block", "Block of Coal", "minecraft:coal_block", 16000, 1.25, 2, 1),
        new Solid("log", "Oak Log", "minecraft:oak_log", 300, 1, 1, 4),
        new Solid("planks", "Oak Planks", "minecraft:oak_planks", 300, 1, 1, 2),
        new Solid("lignite", "Lignite", "hbm:lignite", 1200, 1.25, 2, 1),
        new Solid("coke_coal", "Coal Coke", "hbm:coke_coal", 3200, 1.25, 2, 1),
        new Solid("briquette_coal", "Coal Briquette", "hbm:briquette_coal", 2000, 1.25, 2, 1),
        new Solid("solid_fuel", "Solid Fuel", "hbm:solid_fuel", 3200, 1.5, 3, 1),
        new Solid("presto", "Solid Fuel Presto Log", "hbm:solid_fuel_presto", 8000, 1.5, 3, 1),
        new Solid("triplet", "Solid Fuel Presto Triplet", "hbm:solid_fuel_presto_triplet", 40000, 1.5, 3, 1),
        new Solid("balefire_solid", "Balefire Solid Fuel", "hbm:solid_fuel_bf", 32000, 0.5, 15, 1),
        new Solid("rocket_fuel", "Rocket Fuel", "hbm:rocket_fuel", 6400, 1.5, 5, 1));

    /** An RTG pellet: its heat, and how long it lasts in ticks. */
    private record Pellet(String key, String name, int heat, double life) {}

    private static final List<Pellet> PELLETS = List.of(
        new Pellet("radium", "Radium-226", 3, 11_520_000_000d),
        new Pellet("weak", "Weak", 5, 720_000_000),
        new Pellet("rtg", "Plutonium-238", 10, 631_440_000),
        new Pellet("strontium", "Strontium-90", 15, 208_800_000),
        new Pellet("cobalt", "Cobalt-60", 15, 38_160_000),
        new Pellet("actinium", "Actinium-227", 20, 156_960_000),
        new Pellet("americium", "Americium-241", 20, 3_384_000_000d),
        new Pellet("polonium", "Polonium-210", 50, 9_936_000),
        new Pellet("gold", "Gold-198", 200, 194_400),
        new Pellet("lead", "Lead-209", 600, 21_600),
        new Pellet("balefire", "Balefire", 6000, 12_000));

    /** A cooling step: {@code in} mB of the hot fluid give {@code out} mB of the cold one and {@code heat}. */
    private record Cooling(String key, String name, String cold, int in, int out, int heat, double exchanger) {}

    private static final List<Cooling> STEAMS = List.of(
        new Cooling("steam", "Steam", "spentsteam", 100, 1, 200, 0.5),
        new Cooling("hotsteam", "Dense Steam", "steam", 1, 10, 2, 0.5),
        new Cooling("superhotsteam", "Super Dense Steam", "hotsteam", 1, 10, 18, 0.5),
        new Cooling("ultrahotsteam", "Ultra Dense Steam", "superhotsteam", 1, 10, 120, 0.5));

    /** What a heat exchanging heater takes. */
    private static final List<Cooling> HOT = hot();

    private static List<Cooling> hot() {
        final List<Cooling> out = new ArrayList<>(STEAMS);
        out.add(new Cooling("coolant_hot", "Hot Coolant", "coolant", 1, 1, 300, 1));
        out.add(new Cooling("perfluoromethyl_hot", "Hot Perfluoromethyl", "perfluoromethyl", 1, 1, 300, 1));
        out.add(new Cooling("sodium_hot", "Hot Liquid Sodium", "sodium", 1, 1, 400, 1));
        out.add(new Cooling("lead_hot", "Hot Liquid Lead", "lead", 1, 1, 680, 1));
        out.add(new Cooling("heavywater_hot", "Hot Heavy Water", "heavywater", 1, 1, 300, 1));
        out.add(new Cooling("thorium_salt_hot", "Hot Liquid Thorium Salt", "thorium_salt_depleted", 1, 1, 400, 1));
        out.add(new Cooling("mug_hot", "Hot Mug Root Beer", "mug", 1, 1, 400, 1));
        out.add(new Cooling("blood_hot", "Hot Blood", "blood", 1, 1, 500, 1));
        out.add(new Cooling("hotoil", "Hot Crude Oil", "oil", 1, 1, 10, 1));
        out.add(new Cooling("hotoil_ds", "Desulfurized Hot Crude Oil", "oil_ds", 1, 1, 10, 1));
        out.add(new Cooling("hotcrackoil", "Hot Cracked Oil", "crackoil", 1, 1, 10, 1));
        out.add(new Cooling("hotcrackoil_ds", "Desulfurized Hot Cracked Oil", "crackoil_ds", 1, 1, 10, 1));
        return List.copyOf(out);
    }

    /** What a boiler heats: {@code heat} TU turn 1 mB into {@code amount} mB. */
    private record Heating(String key, String name, int heat, String hot, int amount) {}

    private static final List<Heating> BOILED = List.of(
        new Heating("water", "Water", 200, "steam", 100),
        new Heating("oil", "Crude Oil", 10, "hotoil", 1),
        new Heating("oil_ds", "Desulfurized Crude Oil", 10, "hotoil_ds", 1),
        new Heating("crackoil", "Cracked Oil", 10, "hotcrackoil", 1),
        new Heating("crackoil_ds", "Desulfurized Cracked Oil", 10, "hotcrackoil_ds", 1),
        new Heating("air", "Compressed Air", 5, "airblast", 1));

    /** The electric heater's draw at each setting. */
    private static final int[] ELECTRIC_HE = { 0, 200, 527, 931, 1392, 1903, 2457, 3049, 3675, 4334, 5023 };

    private final boolean next;

    private Ntm(final boolean next) {
        this.next = next;
    }

    /** Every NTM card. {@code next}: NTM NEXT (26.2, 26.3), which differs from NTM Continuum in a few places. */
    public static List<PowerSource> sources(final boolean next) {
        final Ntm ntm = new Ntm(next);
        return List.of(
            ntm.diesel(),
            ntm.woodBurner(),
            ntm.rtg(),
            ntm.radiolysis(),
            ntm.radGen(),
            ntm.battery(),
            ntm.flare(),
            ntm.combustionEngine(),
            ntm.turbofan(),
            ntm.gasTurbine(),
            ntm.stirling("ntm_stirling", "Stirling Engine", 300),
            ntm.stirling("ntm_stirling_steel", "Heavy Stirling Engine", 1500),
            ntm.boiler("ntm_boiler", "Boiler"),
            ntm.boiler("ntm_industrial_boiler", "Industrial Boiler"),
            ntm.steamEngine(),
            ntm.industrialTurbine(),
            ntm.largeTurbine(),
            ntm.leviathan(),
            ntm.condenser(),
            ntm.zirnox(),
            ntm.solarBoiler(),
            ntm.fusion(),
            ntm.dfc());
    }

    // ---- generators ----

    private PowerSource diesel() {
        final List<Fuel> fuels = graded(Grade.MEDIUM, Grade.HIGH, Grade.AERO);
        return card("ntm_diesel", "Diesel Generator", PowerGroup.BURNERS, "Refined fuel to HE, 1 mB a tick.",
            List.of(fuelSelect("fuel", "Fuel", fuels, "diesel")), read -> {
                final Fuel fuel = find(read.select("fuel"));
                final double efficiency = fuel.grade() == Grade.MEDIUM ? 0.5 : fuel.grade() == Grade.HIGH ? 0.75 : 0.1;
                final Flows in = new Flows();
                in.fluid(fuel.key(), 20);
                return model((long) ((fuel.comb() / 1000) * efficiency), in, new Flows(),
                    stat("Fuel use", "1 mB/t"), stat("Efficiency", percent(efficiency)));
            });
    }

    private PowerSource woodBurner() {
        final List<Option> options = new ArrayList<>();
        for (final Solid solid : SOLIDS) options.add(new Option(solid.key(), solid.name()));
        for (final Fuel fuel : FUELS) options.add(new Option(fuel.key(), fuel.name()));
        return card("ntm_wood_burner", "Wood Burner", PowerGroup.BURNERS, "Solid fuel or a burnable fluid.",
            List.of(new PowerSetting.Select("fuel", "Fuel", options, "coal")), read -> {
                final String key = read.select("fuel");
                final Flows in = new Flows();
                for (final Solid solid : SOLIDS) {
                    if (!solid.key().equals(key)) continue;
                    final int ticks = solid.burn() * solid.wood();
                    in.item(solid.id(), 20.0 / ticks);
                    return model(100, in, new Flows(), stat("Burns", seconds(ticks) + " each"));
                }
                final Fuel fuel = find(key);
                in.fluid(fuel.key(), 40);
                return model(fuel.flam() * 2 / 2000, in, new Flows(), stat("Fuel use", "2 mB/t"));
            });
    }

    private PowerSource rtg() {
        return card("ntm_rtg", "RT Generator", PowerGroup.BURNERS, "Decay heat, up to 3,000 HE/t.",
            List.of(pelletSelect(), number("count", "Pellets", 1, 15, 1, 15)), read -> {
                final Pellet pellet = pellet(read.select("pellet"));
                final int count = (int) read.number("count");
                final int heat = count * pellet.heat();
                final Flows in = new Flows();
                in.item(pelletId(pellet), count * 20 / pellet.life());
                return model(5L * Math.min(heat, 600), in, new Flows(), stat("Heat", Numbers.number(heat)),
                    stat("Pellet life", duration(pellet.life())));
            });
    }

    private PowerSource radiolysis() {
        return card("ntm_radiolysis", "Radiolysis Chamber", PowerGroup.BURNERS,
            "RTG pellets to HE; hot enough, they split water too.",
            List.of(pelletSelect(), number("count", "Pellets", 1, 10, 1, 10), new PowerSetting.Select("input",
                "Input", List.of(new Option("none", "Nothing"), new Option("water", "Water")), "none")),
            read -> {
                final Pellet pellet = pellet(read.select("pellet"));
                final int count = (int) read.number("count");
                final int heat = count * pellet.heat();
                final Flows in = new Flows();
                final Flows out = new Flows();
                in.item(pelletId(pellet), count * 20 / pellet.life());
                final List<Stat> stats = new ArrayList<>();
                stats.add(stat("Heat", Numbers.number(heat)));
                stats.add(stat("Pellet life", duration(pellet.life())));
                if ("water".equals(read.select("input"))) {
                    if (heat > 100) {
                        final int every = (int) Math.max(-0.1 * (heat - 100) + 30, 5);
                        in.fluid("water", 100 * 20.0 / every);
                        out.fluid("peroxide", 80 * 20.0 / every);
                        out.fluid("hydrogen", 20 * 20.0 / every);
                    } else {
                        stats.add(stat("Water", "needs more than 100 heat"));
                    }
                }
                return model(10L * heat, in, out, stats);
            });
    }

    private PowerSource radGen() {
        record Waste(String key, String name, int he, int ticks, String out) {}
        final List<Waste> waste = List.of(
            new Waste("nuclear_waste_short", "Short-Lived Waste Drum", 1500, 36_000, "nuclear_waste_short_depleted"),
            new Waste("nuclear_waste_short_tiny", "Short-Lived Waste, Tiny", 150, 3600,
                "nuclear_waste_short_depleted_tiny"),
            new Waste("nuclear_waste_long", "Long-Lived Waste Drum", 500, 144_000, "nuclear_waste_long_depleted"),
            new Waste("nuclear_waste_long_tiny", "Long-Lived Waste, Tiny", 50, 14_400,
                "nuclear_waste_long_depleted_tiny"),
            new Waste("scrap_nuclear", "Nuclear Scrap", 50, 6000, null),
            new Waste("gem_rad", "Radioactive Gem", 25_000, 36_000, "minecraft:diamond"));
        final List<Option> options = new ArrayList<>();
        for (final Waste one : waste) options.add(new Option(one.key(), one.name()));
        return card("ntm_radgen", "Radiation Generator", PowerGroup.BURNERS, "Nuclear waste to HE, 12 channels.",
            List.of(new PowerSetting.Select("fuel", "Fuel", options, "nuclear_waste_short"),
                number("channels", "Channels", 1, 12, 1, 12)),
            read -> {
                Waste fuel = waste.get(0);
                for (final Waste one : waste) if (one.key().equals(read.select("fuel"))) fuel = one;
                final int channels = (int) read.number("channels");
                final double perSecond = channels * 20.0 / fuel.ticks();
                final Flows in = new Flows();
                final Flows out = new Flows();
                in.item(wasteId(fuel.key()), perSecond);
                if (fuel.out() != null) out.item(fuel.out().contains(":") ? fuel.out() : wasteId(fuel.out()), perSecond);
                return model((long) channels * fuel.he(), in, out, stat("Each lasts", seconds(fuel.ticks())));
            });
    }

    /** NEXT's waste drums are an item per isotope; all of them make the same, so uranium-235's stands for them. */
    private String wasteId(final String name) {
        return "hbm:" + name + (next && name.startsWith("nuclear_waste") ? "_uranium235" : "");
    }

    private PowerSource battery() {
        record Cell(String key, String name, int he) {}
        final List<Cell> cells = List.of(new Cell("waste", "Nuclear Waste", 150), new Cell("ra226", "Radium-226", 200),
            new Cell("tc99", "Technetium-99", 500), new Cell("co60", "Cobalt-60", 750),
            new Cell("pu238", "Plutonium-238", 1000), new Cell("po210", "Polonium-210", 1250),
            new Cell("au198", "Gold-198", 1500), new Cell("pb209", "Lead-209", 2000),
            new Cell("am241", "Americium-241", 2500));
        final List<Option> options = new ArrayList<>();
        for (final Cell cell : cells) options.add(new Option(cell.key(), cell.name()));
        return card("ntm_battery", "Self-Charging Battery", PowerGroup.BURNERS,
            "A battery socket that never runs out.", List.of(new PowerSetting.Select("cell", "Battery", options, "pu238")),
            read -> {
                Cell cell = cells.get(0);
                for (final Cell one : cells) if (one.key().equals(read.select("cell"))) cell = one;
                return model(cell.he(), new Flows(), new Flows(), stat("Needs", "one " + cell.name() + " battery"));
            });
    }

    private PowerSource flare() {
        return card("ntm_flare", "Flare Stack", PowerGroup.BURNERS, "Burns off gas and oil for a little HE.",
            List.of(fuelSelect("fluid", "Fluid", FUELS, "gas"), number("speed", "Speed upgrades", 0, 3, 1, 0),
                number("effect", "Effect upgrades", 0, 3, 1, 0)),
            read -> {
                final Fuel fuel = find(read.select("fluid"));
                final int burn = 10 * (1 + (int) read.number("speed"));
                long he = fuel.flam() * burn / 1000 / (GASES.contains(fuel.key()) ? 5 : 10);
                he += he * (int) read.number("effect") / 3;
                final Flows in = new Flows();
                in.fluid(fuel.key(), burn * 20);
                return model(he, in, new Flows(), stat("Burns", burn + " mB/t"));
            });
    }

    // ---- engines ----

    private PowerSource combustionEngine() {
        // Piston efficiency by grade: LOW, MEDIUM, HIGH, AERO, GAS.
        final Map<String, double[]> pistons = new LinkedHashMap<>();
        pistons.put("steel", new double[] { 1, 0.75, 0.25, 0, 0 });
        pistons.put("dura", new double[] { 0.5, 1, 0.9, 0.5, 0 });
        pistons.put("desh", new double[] { 0, 0.5, 1, 0.75, 0 });
        pistons.put("starmetal", new double[] { 0.5, 0.75, 1, 0.9, 0.5 });
        final List<Option> options = List.of(new Option("steel", "Steel"), new Option("dura", "High Speed Steel"),
            new Option("desh", "Desh"), new Option("starmetal", "Starmetal"));
        return card("ntm_combustion_engine", "Industrial Combustion Engine", PowerGroup.ENGINES,
            "The piston set decides which fuels it burns well.",
            List.of(fuelSelect("fuel", "Fuel", graded(Grade.LOW, Grade.MEDIUM, Grade.HIGH, Grade.AERO, Grade.GAS),
                "diesel"), new PowerSetting.Select("piston", "Piston set", options, "desh"),
                number("throttle", "Throttle", 0, 30, 1, 30)),
            read -> {
                final Fuel fuel = find(read.select("fuel"));
                final double efficiency = pistons.get(read.select("piston"))[fuel.grade().ordinal()];
                if (efficiency <= 0) return warning("This piston set can't burn " + fuel.name() + ".");
                // Tenths of a mB a tick.
                final int burn = (int) read.number("throttle") * 2;
                final Flows in = new Flows();
                in.fluid(fuel.key(), burn * 2);
                return model((long) (burn * (fuel.comb() / 10_000D) * efficiency), in, new Flows(),
                    stat("Fuel use", Numbers.number(burn / 10.0) + " mB/t"), stat("Efficiency", percent(efficiency)));
            });
    }

    private PowerSource turbofan() {
        return card("ntm_turbofan", "Turbofan", PowerGroup.ENGINES, "Jet fuels only; the afterburner burns more.",
            List.of(fuelSelect("fuel", "Fuel", graded(Grade.AERO), "kerosene"),
                number("afterburner", "Afterburner", 0, 3, 1, 0)),
            read -> {
                final Fuel fuel = find(read.select("fuel"));
                final int afterburner = (int) read.number("afterburner");
                final int burn = 1 + afterburner;
                final Flows in = new Flows();
                in.fluid(fuel.key(), burn * 20);
                return model((int) ((fuel.comb() / 1000) * burn * (1 + Math.min(afterburner / 3D, 4))), in,
                    new Flows(), stat("Fuel use", burn + " mB/t"));
            });
    }

    private PowerSource gasTurbine() {
        return card("ntm_gas_turbine", "Gas Turbine", PowerGroup.ENGINES,
            "Gas fuels; also boils water into Dense Steam.",
            List.of(fuelSelect("fuel", "Fuel", graded(Grade.GAS), "petroleum"),
                number("throttle", "Throttle %", 0, 100, 1, 100)),
            read -> {
                final Fuel fuel = find(read.select("fuel"));
                final int most = switch (fuel.key()) {
                    case "gas" -> 50;
                    case "syngas" -> 10;
                    case "oxyhydrogen" -> 100;
                    default -> 5;
                };
                final int throttle = (int) read.number("throttle");
                final double burn = most * 0.05 + most * throttle / 100D;
                final long energy = fuel.comb() / 1000;
                final long he = (long) (most * (double) energy * (int) (throttle * 0.9D) / 90D);
                final int hottest = (int) Math.floor(800D - Math.exp(-fuel.comb() / 100_000D) * 300D);
                final int temperature = 300 + throttle * 5 * (hottest - 300) / 500;
                final long water = (long) Math.floor(most * (double) energy * (temperature - 300) / 220_000D);
                final Flows in = new Flows();
                final Flows out = new Flows();
                in.fluid(fuel.key(), burn * 20);
                in.fluid("lubricant", 2);
                in.fluid("water", water * 20);
                out.fluid("hotsteam", water * 200);
                return model(he, in, out, stat("Fuel use", Numbers.number(burn) + " mB/t"),
                    stat("Water", water + " mB/t"));
            });
    }

    private PowerSource stirling(final String id, final String name, final int limit) {
        return card(id, name, PowerGroup.ENGINES,
            "Half the heat under it becomes HE; above " + Numbers.number(limit) + " TU/t the cog breaks.",
            heatSettings(), read -> {
                final Heat heat = heat(read);
                if (heat.tu() > limit)
                    return warning("Too much heat: the cog breaks above " + Numbers.number(limit) + " TU/t.");
                final List<Stat> stats = new ArrayList<>(heat.stats());
                return model((long) (heat.tu() * 0.5) - heat.he(), heat.in(), heat.out(), stats);
            });
    }

    // ---- steam ----

    private PowerSource boiler(final String id, final String name) {
        final List<Option> options = new ArrayList<>();
        for (final Heating heating : BOILED) options.add(new Option(heating.key(), heating.name()));
        final List<PowerSetting> settings = new ArrayList<>();
        settings.add(new PowerSetting.Select("input", "Input", options, "water"));
        settings.addAll(heatSettings());
        return card(id, name, PowerGroup.STEAM, "Turns water into Steam, or heats oil or air.", settings, read -> {
            Heating heating = BOILED.get(0);
            for (final Heating one : BOILED) if (one.key().equals(read.select("input"))) heating = one;
            final Heat heat = heat(read);
            // A boiler turns over at most its water tank in a tick.
            final int tank = "ntm_boiler".equals(id) ? 16_000 : 64_000;
            final double wanted = heat.tu() / (double) heating.heat();
            final double ops = Math.min(wanted, tank);
            if (wanted > tank) heat.stats()
                .add(stat("Boiler", "capped at " + Numbers.number(tank) + " mB/t in"));
            final Flows in = heat.in();
            final Flows out = heat.out();
            in.fluid(heating.key(), ops * 20);
            out.fluid(heating.hot(), ops * heating.amount() * 20);
            return model(-heat.he(), in, out, heat.stats());
        });
    }

    /** What the heat source under a boiler or Stirling adds: its settings, shown only for the chosen source. */
    private List<PowerSetting> heatSettings() {
        final List<Option> solids = new ArrayList<>();
        for (final Solid solid : SOLIDS) solids.add(new Option(solid.key(), solid.name()));
        final List<Option> burned = new ArrayList<>();
        for (final Fuel fuel : FUELS) burned.add(new Option(fuel.key(), fuel.name()));
        final List<Option> hot = new ArrayList<>();
        for (final Cooling cooling : HOT) hot.add(new Option(cooling.key(), cooling.name()));
        final Condition slot = new Condition("heat", "firebox|oven");
        return List.of(
            new PowerSetting.Select("heat", "Heat source",
                List.of(new Option("firebox", "Firebox"), new Option("oven", "Heating Oven"),
                    new Option("oil", "Fluid Burner"), new Option("electric", "Electric Heater"),
                    new Option("exchanger", "Heat Exchanging Heater"), new Option("other", "Other heat")),
                "firebox"),
            new PowerSetting.Select("solid", "Fuel", solids, "coal", slot, Map.of()),
            new PowerSetting.Select("burned", "Burned fluid", burned, "heatingoil", new Condition("heat", "oil"),
                Map.of()),
            new PowerSetting.Number("rate", "Burn mB/t", 1, 40, 1, 10, null, new Condition("heat", "oil")),
            new PowerSetting.Number("electric", "Heater setting", 0, 10, 1, 5, null,
                new Condition("heat", "electric")),
            new PowerSetting.Select("hot", "Hot fluid", hot, "coolant_hot", new Condition("heat", "exchanger"),
                Map.of()),
            new PowerSetting.Number("amount", "Hot fluid mB/t", 1, 24_000, 100, 100, null,
                new Condition("heat", "exchanger")),
            new PowerSetting.Number("tu", "Heat TU/t", 0, 1_000_000, 100, 1000, null, new Condition("heat", "other")));
    }

    private record Heat(double tu, long he, Flows in, Flows out, List<Stat> stats) {}

    private Heat heat(final SettingsReader read) {
        final Flows in = new Flows();
        final Flows out = new Flows();
        final List<Stat> stats = new ArrayList<>();
        double tu = 0;
        long he = 0;
        final String source = read.select("heat");
        if ("firebox".equals(source) || "oven".equals(source)) {
            final boolean oven = "oven".equals(source);
            Solid solid = SOLIDS.get(0);
            for (final Solid one : SOLIDS) if (one.key().equals(read.select("solid"))) solid = one;
            // The class's time factor first, then the oven's eighth, each cut to whole ticks.
            final int ticks = (int) ((int) (solid.burn() * solid.time()) * (oven ? 0.125 : 1));
            tu = (int) ((oven ? 500 : 100) * solid.heat());
            in.item(solid.id(), 20.0 / ticks);
        } else if ("oil".equals(source)) {
            final Fuel fuel = find(read.select("burned"));
            final int rate = (int) read.number("rate");
            final int overdrive = (rate - 1) / 10;
            // The burner's own two steps, played until they settle. Below a full store it burns its whole rate, what
            // sits above takes a tenth of what is stored, and only then is the store cut back to its size.
            final long made = fuel.flam() / 1000 * rate;
            final long cap = 500_000L * (overdrive + 1);
            long stored = 0;
            long burns = 0;
            long taken = 0;
            for (int tick = 0; tick < 2000; tick++) {
                stored = Math.min(stored, cap);
                final boolean lit = stored < cap;
                if (lit) stored += made;
                final long pulled = (long) Math.ceil(stored * 0.1D);
                stored -= pulled;
                if (tick < 1000) continue;
                if (lit) burns++;
                taken += pulled;
            }
            final double burned = rate * burns / 1000D;
            tu = taken / 1000D;
            in.fluid(fuel.key(), burned * 20);
            if (overdrive > 0) stats.add(stat("Overdrive upgrades", Integer.toString(overdrive)));
            if (burned < rate)
                stats.add(stat("Burner", "uses " + Numbers.formatAmount(burned) + " mB/t and loses some heat"));
        } else if ("electric".equals(source)) {
            final int setting = (int) read.number("electric");
            tu = setting * 100;
            he = ELECTRIC_HE[setting];
            stats.add(stat("Heater draws", Numbers.number(he) + " HE/t"));
        } else if ("exchanger".equals(source)) {
            Cooling cooling = HOT.get(0);
            for (final Cooling one : HOT) if (one.key().equals(read.select("hot"))) cooling = one;
            // Its tanks hold 24,000 mB each, which caps what it can cool in a tick.
            final int ops = Math
                .min(Math.min((int) read.number("amount"), 24_000) / cooling.in(), 24_000 / cooling.out());
            tu = cooling.heat() * ops * cooling.exchanger();
            in.fluid(cooling.key(), ops * cooling.in() * 20);
            out.fluid(cooling.cold(), ops * cooling.out() * 20);
        } else {
            tu = read.number("tu");
        }
        stats.add(0, stat("Heat", Numbers.number(tu) + " TU/t"));
        return new Heat(tu, he, in, out, stats);
    }

    private PowerSource solarBoiler() {
        return card("ntm_solar_boiler", "Solar Tower Boiler", PowerGroup.PASSIVE,
            "Steam at noon from mirrors aimed at it.", List.of(number("mirrors", "Mirrors", 1, 5000, 50, 250)),
            read -> {
                // Each mirror gives 4 heat at noon.
                final int water = Math.min((int) read.number("mirrors") * 4 / 50, 100);
                final Flows in = new Flows();
                final Flows out = new Flows();
                in.fluid("water", water * 20);
                out.fluid("steam", water * 100 * 20);
                return model(0, in, out, stat("Peak", "at noon under a clear sky"));
            });
    }

    // ---- turbines ----

    private PowerSource steamEngine() {
        return card("ntm_steam_engine", "Steam Engine", PowerGroup.TURBINES, "Plain Steam only, at 85%.",
            List.of(number("supply", "Steam mB/t", 100, 2000, 100, 2000)), read -> {
                final int ops = (int) read.number("supply") / 100;
                final Flows in = new Flows();
                final Flows out = new Flows();
                in.fluid("steam", ops * 100 * 20);
                out.fluid("spentsteam", ops * 20);
                return model((long) (ops * 200 * 0.85), in, out);
            });
    }

    private PowerSource industrialTurbine() {
        final Map<String, Integer> intake = Map.of("steam", 150_000, "hotsteam", 15_000, "superhotsteam", 1500,
            "ultrahotsteam", 150);
        return card("ntm_industrial_turbine", "Industrial Steam Turbine", PowerGroup.TURBINES,
            "Its intake falls tenfold for each grade of steam.",
            List.of(steamSelect(), number("load", "Load %", 1, 100, 1, 100)), read -> {
                final Cooling steam = steam(read.select("steam"));
                return turbine(steam, (int) (intake.get(steam.key()) * read.number("load") / 100), 1);
            });
    }

    private PowerSource largeTurbine() {
        return card("ntm_large_turbine", "Large Steam Turbine", PowerGroup.TURBINES, "Up to 102,400 mB/t of any steam.",
            List.of(steamSelect(), number("load", "Load %", 1, 100, 1, 100)), read -> turbine(
                steam(read.select("steam")), (int) (102_400 * read.number("load") / 100), 1));
    }

    private PowerSource leviathan() {
        return card("ntm_leviathan", "Leviathan Steam Turbine", PowerGroup.TURBINES,
            "Takes all the steam it is sent, at 85%.",
            List.of(steamSelect(), number("supply", "Steam mB/t", 0, 1_000_000_000, 1000, 100_000)),
            read -> turbine(steam(read.select("steam")), (int) read.number("supply"), 0.85));
    }

    private PowerModel turbine(final Cooling steam, final int intake, final double efficiency) {
        final long ops = intake / steam.in();
        final Flows in = new Flows();
        final Flows out = new Flows();
        in.fluid(steam.key(), ops * steam.in() * 20.0);
        out.fluid(steam.cold(), ops * steam.out() * 20.0);
        return model((long) (ops * steam.heat() * efficiency), in, out,
            stat("Intake", Numbers.formatAmount(ops * steam.in()) + " mB/t"));
    }

    private PowerSource condenser() {
        record Kind(String key, String name, int most, int he) {}
        final List<Kind> kinds = List.of(new Kind("condenser", "Steam Condenser", 100, 0),
            new Kind("tower_small", "Auxiliary Cooling Tower", 1000, 0),
            new Kind("tower_large", "Cooling Tower", 10_000, 0),
            new Kind("condenser_powered", "High-Power Steam Condenser", 1_000_000, 10));
        final List<Option> options = new ArrayList<>();
        for (final Kind kind : kinds) options.add(new Option(kind.key(), kind.name()));
        return card("ntm_condenser", "Condenser", PowerGroup.TURBINES, "Spent steam back into water.",
            List.of(new PowerSetting.Select("kind", "Type", options, "condenser"),
                number("load", "Load %", 1, 100, 1, 100)),
            read -> {
                Kind kind = kinds.get(0);
                for (final Kind one : kinds) if (one.key().equals(read.select("kind"))) kind = one;
                final long water = (long) (kind.most() * read.number("load") / 100);
                final Flows in = new Flows();
                final Flows out = new Flows();
                in.fluid("spentsteam", water * 20.0);
                out.fluid("water", water * 20.0);
                return model(-kind.he() * water, in, out, stat("Condenses", Numbers.formatAmount(water) + " mB/t"));
            });
    }

    // ---- reactors ----

    private PowerSource zirnox() {
        record Rod(String key, String name, int life, int heat) {}
        final List<Rod> rods = List.of(new Rod("natural_uranium_fuel", "Natural Uranium", 250_000, 30),
            new Rod("uranium_fuel", "Uranium", 200_000, 50), new Rod("thorium_fuel", "Thorium", 200_000, 40),
            new Rod("mox_fuel", "MOX", 165_000, 75), new Rod("plutonium_fuel", "Plutonium", 175_000, 65),
            new Rod("u233_fuel", "Uranium-233", 150_000, 100), new Rod("u235_fuel", "Uranium-235", 165_000, 85),
            new Rod("les_fuel", "LES", 150_000, 150), new Rod("zfb_mox_fuel", "ZFB MOX", 50_000, 35));
        final List<Option> options = new ArrayList<>();
        for (final Rod rod : rods) options.add(new Option(rod.key(), rod.name()));
        final Condition breeds = new Condition("breed", "th232_fuel|lithium_fuel");
        return card("ntm_zirnox", "ZIRNOX Nuclear Reactor", PowerGroup.REACTORS,
            "Super Dense Steam from fuel rods cooled by CO2.",
            List.of(new PowerSetting.Select("rod", "Fuel rod", options, "uranium_fuel"),
                number("rods", "Fuel rods", 1, 24, 1, 8),
                number("neighbours", "Fuel rods beside each", 0, 4, 1, 2),
                new PowerSetting.Select("breed", "Breeding rod", List.of(new Option("none", "None"),
                    new Option("th232_fuel", "Thorium-232"), new Option("lithium_fuel", "Lithium")), "none"),
                new PowerSetting.Number("breedrods", "Breeding rods", 0, 23, 1, 4, null, breeds),
                new PowerSetting.Number("breedneighbours", "Fuel rods beside each", 0, 4, 1, 2, null, breeds),
                number("co2", "CO2 in the tank mB", 0, 16_000, 500, 14_000)),
            read -> {
                Rod rod = rods.get(0);
                for (final Rod one : rods) if (one.key().equals(read.select("rod"))) rod = one;
                final int count = (int) read.number("rods");
                final int operations = 1 + (int) read.number("neighbours");
                final Flows in = new Flows();
                final Flows out = new Flows();
                final String breed = read.select("breed");
                final int breeding = "none".equals(breed) ? 0 : (int) read.number("breedrods");
                if (count + breeding > 24) return warning("A ZIRNOX holds 24 rods.");
                in.item("hbm:rod_zirnox_" + rod.key(), count * operations * 20.0 / rod.life());
                out.item("hbm:rod_zirnox_depleted_" + rod.key(), count * operations * 20.0 / rod.life());
                if (breeding > 0) {
                    final double bred = breeding * (int) read.number("breedneighbours") * 20.0 / 20_000;
                    in.item("hbm:rod_zirnox_" + breed, bred);
                    out.item("th232_fuel".equals(breed) ? "hbm:rod_zirnox_thorium_fuel" : "hbm:rod_zirnox_tritium",
                        bred);
                }
                final int co2 = (int) read.number("co2");
                if (co2 == 0) return warning("Without CO2 the heat never leaves, and it melts down.");
                // The heat where each tick's cooling (heat x pressure / 1e6) equals what the rods add.
                final double added = (double) count * operations * rod.heat();
                final double heat = 16_000 * (Math.sqrt(1 + added * 1e6 / (16_000.0 * co2)) - 1);
                final double pressure = 2 * co2 + heat * co2 / 16_000;
                if (heat > 100_000 || pressure > 100_000)
                    return warning("Too many rods for this much CO2: it melts down.");
                final long steam = heat <= 10_256 ? 0
                    : (long) ((heat - 10_256) / 100_000 * Math.min(co2 / 14_000.0, 1) * 25 * (next ? 5 : 7.5));
                in.fluid("water", steam * 20.0);
                out.fluid("superhotsteam", steam * 20.0);
                final List<Stat> stats = new ArrayList<>();
                stats.add(stat("Heat", Numbers.number(Math.round(heat))));
                stats.add(stat("Pressure", Numbers.number(Math.round(pressure))));
                if (steam == 0) stats.add(stat("Steam", "none below 10,256 heat"));
                return model(0, in, out, stats);
            });
    }

    // ---- endgame ----

    private PowerSource fusion() {
        record Reaction(String key, String name, long ignition, long plasma, String[] in, int[] amounts, String out,
            int count) {}
        final List<Reaction> reactions = List.of(
            new Reaction("dd", "Deuterium", 750_000, 1_000_000, new String[] { "deuterium" }, new int[] { 20 },
                "fluid:helium4", 1000),
            new Reaction("do", "Deuterium-Oxygen", 250_000, 1_250_000, new String[] { "deuterium", "oxygen" },
                new int[] { 10, 10 }, "item:pellet_charged", 1),
            new Reaction("dt", "Deuterium-Tritium", 750_000, 3_750_000, new String[] { "deuterium", "tritium" },
                new int[] { 10, 10 }, "fluid:helium4", 1000),
            new Reaction("tcl", "Tritium-Chlorine", 2_500_000, 6_250_000, new String[] { "tritium", "chlorine" },
                new int[] { 10, 10 }, "item:powder_chlorophyte", 1),
            new Reaction("h3", "Helium-3", 500_000, 3_750_000, new String[] { "helium3" }, new int[] { 20 },
                "fluid:helium4", 1000),
            new Reaction("th4", "Tritium-Helium-4", 875_000, 4_000_000, new String[] { "tritium", "helium4" },
                new int[] { 10, 10 }, "item:pellet_charged", 1),
            new Reaction("cl", "Chlorine", 3_750_000, 10_000_000, new String[] { "chlorine" }, new int[] { 20 },
                "item:powder_chlorophyte", 1),
            new Reaction("dhc", "Deuterated Hydrocarbon", 10_000_000, 25_000_000, new String[] { "dhc" },
                new int[] { 20 }, "item:powder_chlorophyte", 1),
            new Reaction("bf", "Balefire-Antimatter", 1_000_000, 12_500_000, new String[] { "balefire", "amat" },
                new int[] { 15, 5 }, "item:powder_balefire", 1),
            new Reaction("stellar", "Stellar Plasma", 10_000_000, 50_000_000, new String[] { "stellar_flux" },
                new int[] { 5 }, "item:powder_gold", 1));
        final double[] share = { 1, 0.625, 0.5, 0.4375 };
        final List<Option> options = new ArrayList<>();
        for (final Reaction reaction : reactions) options.add(new Option(reaction.key(), reaction.name()));
        return card("ntm_fusion", "Fusion Reactor Vessel", PowerGroup.ENDGAME,
            "A torus, its klystrons and the machines that take the plasma.",
            List.of(new PowerSetting.Select("reaction", "Fuel", options, "dt"),
                new PowerSetting.Select("receiver", "Plasma goes to",
                    List.of(new Option("mhdt", "MHD Turbines"), new Option("boiler", "Fusion Boilers")), "mhdt"),
                number("receivers", "Turbines or boilers", 1, 3, 1, 2),
                number("collectors", "Collectors", 0, 2, 1, 0),
                new PowerSetting.Select("ignition", "Lit by",
                    List.of(new Option("auto", "Auto"), new Option("klystrons", "Klystrons"),
                        new Option("coupler", "A second torus")),
                    "auto")),
            read -> {
                Reaction reaction = reactions.get(0);
                for (final Reaction one : reactions) if (one.key().equals(read.select("reaction"))) reaction = one;
                final int receivers = (int) read.number("receivers");
                final int collectors = (int) read.number("collectors");
                // Klystrons give up to 1,000,000 KyU/t each, at 1 HE a KyU. A coupler passes plasma on from another
                // torus instead. Each of those takes one of the torus's four arms, as every turbine, boiler and
                // collector does.
                // Auto takes klystrons while their arms fit, and a coupler otherwise.
                final long needed = (reaction.ignition() + 999_999) / 1_000_000;
                final boolean coupled = "coupler".equals(read.select("ignition"))
                    || "auto".equals(read.select("ignition")) && needed + receivers + collectors > 4;
                final long klystrons = coupled ? 0 : needed;
                if (klystrons > 3) return warning("Klystrons can't light this fuel. Light it from a second torus.");
                if ((coupled ? 1 : klystrons) + receivers + collectors > 4)
                    return warning("Too many parts for the torus's four arms.");
                final Flows in = new Flows();
                final Flows out = new Flows();
                for (int i = 0; i < reaction.in().length; i++) in.fluid(reaction.in()[i], reaction.amounts()[i] * 20.0);
                // A cycle takes 100 ticks, and each collector adds half again.
                final double made = reaction.count() * (1 + 0.5 * collectors) / 5;
                final String product = reaction.out().substring(reaction.out().indexOf(':') + 1);
                if (reaction.out().startsWith("fluid:")) out.fluid(product, made);
                else out.item("hbm:" + product, made);
                // Klystrons breathe compressed air.
                if (!coupled) in.fluid("air", klystrons * 2500 * 20.0);
                final double plasma = reaction.plasma() * share[receivers - 1];
                long he = (coupled ? 0 : -reaction.ignition()) - 25_000;
                double coolant = 5;
                final List<Stat> stats = new ArrayList<>();
                if (coupled) stats.add(
                    stat("Coupler", Numbers.formatAmount(reaction.ignition()) + " KyU/t from another torus"));
                else stats.add(
                    stat("Klystrons", klystrons + " at " + Numbers.formatAmount(reaction.ignition()) + " KyU/t"));
                stats.add(stat("Plasma each", Numbers.formatAmount(plasma) + " TU/t"));
                if ("mhdt".equals(read.select("receiver"))) {
                    long each = (long) Math.floor(plasma * 1.35);
                    if (plasma < 5_000_000) {
                        each /= 2;
                        stats.add(stat("Turbines", "half power below 5M plasma"));
                    }
                    he += each * receivers;
                    coolant += 50 * receivers;
                } else {
                    // A fusion boiler's tanks hold 32,000 mB, which caps what it boils in a tick.
                    final double water = Math.min(plasma / 200, 32_000) * receivers;
                    if (plasma / 200 > 32_000) stats.add(stat("Boilers", "capped at 32,000 mB/t each"));
                    in.fluid("water", water * 20);
                    out.fluid("superhotsteam", water * 20);
                }
                in.fluid("perfluoromethyl_cold", coolant * 20);
                out.fluid("perfluoromethyl", coolant * 20);
                return model(he, in, out, stats);
            });
    }

    private PowerSource dfc() {
        record Core(String key, String name, int power) {}
        record Burned(String key, String name, float efficiency) {}
        final List<Core> cores = List.of(new Core("sing", "Singularity", 500), new Core("wormhole", "Wormhole", 650),
            new Core("eyeofharmony", "Eye of Harmony", 800), new Core("thingy", "Thingy", 2500));
        final List<Burned> fuels = List.of(new Burned("hydrogen", "Liquid Hydrogen", 1.0F),
            new Burned("deuterium", "Deuterium", 1.5F), new Burned("tritium", "Tritium", 1.7F),
            new Burned("oxygen", "Liquid Oxygen", 1.2F), new Burned("peroxide", "Hydrogen Peroxide", 1.4F),
            new Burned("xenon", "Xenon Gas", 1.5F), new Burned("sas3", "Schrabidium Trisulfide", 2.0F),
            new Burned("balefire", "BF Rocket Fuel", 2.5F), new Burned("amat", "Antimatter", 2.2F),
            new Burned("aschrab", "Antischrabidium", 2.7F));
        final List<Option> coreOptions = new ArrayList<>();
        for (final Core core : cores) coreOptions.add(new Option(core.key(), core.name()));
        final List<Option> fuelOptions = new ArrayList<>();
        for (final Burned fuel : fuels) fuelOptions.add(new Option(fuel.key(), fuel.name()));
        return card("ntm_dfc", "Dark Fusion Core", PowerGroup.ENDGAME,
            "Emitters into a core, a receiver out, a stabilizer to hold it.",
            List.of(new PowerSetting.Select("core", "Core", coreOptions, "sing"),
                new PowerSetting.Select("first", "Fuel 1", fuelOptions, "deuterium"),
                new PowerSetting.Select("second", "Fuel 2", fuelOptions, "tritium"),
                number("emitters", "Emitters", 1, 16, 1, 1), number("power", "Emitter power %", 1, 100, 1, 100)),
            read -> {
                Core core = cores.get(0);
                for (final Core one : cores) if (one.key().equals(read.select("core"))) core = one;
                Burned first = fuels.get(0), second = fuels.get(0);
                for (final Burned one : fuels) {
                    if (one.key().equals(read.select("first"))) first = one;
                    if (one.key().equals(read.select("second"))) second = one;
                }
                final int emitters = (int) read.number("emitters");
                final int power = (int) read.number("power");
                // One emitter faces the core and the rest fire into its five other sides, or into those feeders.
                // Every emitter passes on 95% of what it makes and is given.
                double joined = 0;
                for (int i = 0; i < emitters; i++) joined += power * 100 * Math.pow(0.95, i == 0 ? 1 : i <= 5 ? 2 : 3);
                final long beam = Math.round(joined);
                final int burned = (int) Math.ceil(beam / 1000D);
                final long output = (long) ((float) (beam * core.power()) * first.efficiency() * second.efficiency());
                final long received = output * 5000;
                // The stabilizers' field has to beat the core's heat from the beam.
                final long field = (long) Math.ceil(beam / 10_000D) + 1;
                final long stabilizer = field * field * field * field;
                final Flows in = new Flows();
                in.fluid(first.key(), burned * 20.0);
                in.fluid(second.key(), burned * 20.0);
                in.fluid("cryogel", (emitters + 1) * 20 * 20.0);
                final List<Stat> stats = new ArrayList<>();
                stats.add(stat("Receiver makes", Numbers.formatAmount(received) + " HE/t"));
                stats.add(stat("Emitters draw", Numbers.formatAmount(500_000L * power * emitters) + " HE/t"));
                stats.add(stat("Stabilizer", "at " + field + "% or more"));
                if (emitters > 1) stats.add(stat("Layout", "up to 5 fire into the sides of the one facing the core"));
                stats.add(stat("Needs", "catalysts in the core and a lens in the stabilizer"));
                return model(received - 500_000L * power * emitters - stabilizer, in, new Flows(), stats);
            });
    }

    // ---- shared ----

    /** A card's flows, one entry per name; a name's later amounts add to it. */
    private final class Flows {

        private final Map<String, Flow> byName = new LinkedHashMap<>();

        void fluid(final String key, final double perSecond) {
            add("fluid:" + fluidId(key), perSecond, PowerModel.Unit.L);
        }

        void item(final String id, final double perSecond) {
            add("item:" + id, perSecond, PowerModel.Unit.ITEM);
        }

        private void add(final String name, final double perSecond, final PowerModel.Unit unit) {
            if (!(perSecond > 0)) return;
            final Flow standing = byName.get(name);
            byName.put(name, new Flow(name, perSecond + (standing == null ? 0 : standing.perSecond()), unit));
        }

        List<Flow> list() {
            return new ArrayList<>(byName.values());
        }
    }

    private String fluidId(final String key) {
        if ("water".equals(key)) return "minecraft:water";
        // NEXT names this one differently.
        if (next && "balefire".equals(key)) return "hbm:balefire_fuel";
        return "hbm:" + key;
    }

    private static PowerModel model(final long he, final Flows in, final Flows out, final Stat... stats) {
        return new PowerModel(he, in.list(), out.list(), List.of(stats));
    }

    private static PowerModel model(final long he, final Flows in, final Flows out, final List<Stat> stats) {
        return new PowerModel(he, in.list(), out.list(), stats);
    }

    private static PowerModel warning(final String text) {
        return new PowerModel(0, List.of(), List.of(), List.of(), List.of(text));
    }

    private static PowerSource card(final String id, final String name, final PowerGroup group, final String blurb,
        final List<PowerSetting> settings, final Function<SettingsReader, PowerModel> compute) {
        return new PowerSource(id, name, group, null, blurb, settings, compute);
    }

    private static Stat stat(final String label, final String value) {
        return new Stat(label, value);
    }

    private static PowerSetting.Number number(final String id, final String label, final double min, final double max,
        final double step, final double value) {
        return new PowerSetting.Number(id, label, min, max, step, value);
    }

    private static Fuel fuel(final String key, final String name, final long flam) {
        return new Fuel(key, name, flam, Grade.NONE, 0);
    }

    private static Fuel fuel(final String key, final String name, final long flam, final Grade grade, final long comb) {
        return new Fuel(key, name, flam, grade, comb);
    }

    private static List<Fuel> graded(final Grade... grades) {
        final List<Fuel> out = new ArrayList<>();
        for (final Fuel fuel : FUELS) for (final Grade grade : grades) if (fuel.grade() == grade) out.add(fuel);
        return out;
    }

    private static Fuel find(final String key) {
        for (final Fuel fuel : FUELS) if (fuel.key().equals(key)) return fuel;
        return FUELS.get(0);
    }

    private static PowerSetting.Select fuelSelect(final String id, final String label, final List<Fuel> fuels,
        final String value) {
        final List<Option> options = new ArrayList<>();
        for (final Fuel fuel : fuels) options.add(new Option(fuel.key(), fuel.name()));
        return new PowerSetting.Select(id, label, options, value);
    }

    private PowerSetting.Select pelletSelect() {
        final List<Option> options = new ArrayList<>();
        for (final Pellet pellet : PELLETS) {
            // NTM NEXT has no balefire pellet.
            if (next && "balefire".equals(pellet.key())) continue;
            options.add(new Option(pellet.key(), pellet.name()));
        }
        return new PowerSetting.Select("pellet", "RTG pellet", options, "rtg");
    }

    private static Pellet pellet(final String key) {
        for (final Pellet pellet : PELLETS) if (pellet.key().equals(key)) return pellet;
        return PELLETS.get(0);
    }

    private static String pelletId(final Pellet pellet) {
        return "rtg".equals(pellet.key()) ? "hbm:pellet_rtg" : "hbm:pellet_rtg_" + pellet.key();
    }

    private static PowerSetting.Select steamSelect() {
        final List<Option> options = new ArrayList<>();
        for (final Cooling steam : STEAMS) options.add(new Option(steam.key(), steam.name()));
        return new PowerSetting.Select("steam", "Steam", options, "steam");
    }

    private static Cooling steam(final String key) {
        for (final Cooling steam : STEAMS) if (steam.key().equals(key)) return steam;
        return STEAMS.get(0);
    }

    private static String percent(final double value) {
        return Numbers.number(value * 100) + "%";
    }

    private static String seconds(final double ticks) {
        return duration(ticks);
    }

    /** Ticks as the largest whole-enough unit: seconds, minutes, hours or days. */
    private static String duration(final double ticks) {
        final double seconds = ticks / 20;
        if (seconds < 120) return Numbers.number(seconds) + " s";
        if (seconds < 7200) return Numbers.number(Math.round(seconds / 6) / 10.0) + " min";
        if (seconds < 172_800) return Numbers.number(Math.round(seconds / 360) / 10.0) + " h";
        return Numbers.formatAmount(Math.round(seconds / 86_400)) + " days";
    }
}
