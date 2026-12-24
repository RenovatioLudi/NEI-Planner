package com.gtnhplanner.data.provider.mods;

import java.lang.reflect.Array;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.annotation.Nullable;

import com.gtnhplanner.ui.card.CardDefaults;
import com.gtnhplanner.compat.jei.ModRecipeHandler;
import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.data.MachineProfile;
import com.gtnhplanner.data.MachineProfileRegistry;
import com.gtnhplanner.data.SettingDef;
import com.gtnhplanner.data.effect.EffectResult;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.flowchart.Port;
import com.gtnhplanner.power.Energy;

/**
 * Mekanism's machines, the official builds and the ports of them. Times are the machines' own constants, draws and
 * conversion rates come from the mod's config, and cards show FE. Three generations of the mod differ:
 * <ul>
 * <li>1.20.1: joules; the config has the energy of a unit of hydrogen ({@code FROM_H2}).</li>
 * <li>1.21.1 and the ports of it: joules.</li>
 * <li>The 26.x code (Version Locked, Fabricated 26): FE itself, with no conversion rate in the config.</li>
 * </ul>
 * Version Locked has its own upgrades. A slot holds up to 128 of them (18 chemical ones), and each adds half to a
 * multiplier that starts at one. The other builds hold eight and multiply by ten to the power of an eighth of the
 * count.
 * The slots a machine only shows (where a chemical can come from, the crystallizer's ore) are not inputs in JEI, so
 * they are off the card already. Mekanism Generators only lists the fission reactor, which is left to the generic
 * reading, as are the boiler, the evaporation tower, the neutron activator and the item to chemical conversions: none
 * of them has a time or a draw of its own.
 */
public final class MekanismReader extends ModReader {

    private static final String NAMESPACE = "mekanism:";
    /** Ends the profile id of a recipe that takes its chemical once a craft: upgrades do not change the amount. */
    private static final String ONCE = "_once";
    /** Ends the profile id of a Version Locked separator recipe without hydrogen: energy upgrades change its draw. */
    private static final String POWERED = "_powered";
    private static final String CONFIG = "mekanism.common.config.MekanismConfig";

    private static final String SPEED_UPGRADES = "mek_speed", ENERGY_UPGRADES = "mek_energy",
        CHEMICAL_UPGRADES = "mek_chemical", FACTORY = "mek_factory";
    /** Set as the card is read: the tier of the factory block chosen as its machine, which outranks the setting. */
    private static final String CHOSEN_FACTORY = "mek_chosen_factory";

    /** A machine's upgrade slot of one kind holds eight, except in Version Locked. */
    private static final int UPGRADES = 8;

    private static final List<String> TIERS = List.of("None", "Basic", "Advanced", "Elite", "Ultimate");
    /** How many crafts each of {@link #TIERS} runs at once. */
    private static final int[] SLOTS = { 1, 3, 5, 7, 9 };

    private enum Api {
        FIRST,
        SECOND,
        THIRD
    }

    private enum Mode {
        /** A craft takes ticks; speed and energy upgrades. */
        TIMED,
        /** A craft takes the recipe's ticks; no upgrades. */
        FIXED,
        /** One craft a tick, twice as many for each speed upgrade. */
        PER_TICK,
        /**
         * As {@link #PER_TICK}, but energy upgrades only add storage and nothing raises the draw of a craft. Version
         * Locked does that for recipes that make hydrogen, and treats the rest as {@link #PER_TICK}.
         */
        SEPARATOR,
        /** No time of its own: the card asks. */
        OPEN
    }

    /** Ticks 0 where the recipe says. The draws are the config's defaults, in joules and in the 26.x code's FE. */
    private enum Machine {

        ENRICHING(Mode.TIMED, 200, "enrichmentChamber", 50, 5, true, false, "enrichment_chamber", "enriching"),
        CRUSHING(Mode.TIMED, 200, "crusher", 50, 8, true, false, "crusher", "crushing"),
        SMELTING(Mode.TIMED, 200, "energizedSmelter", 50, 5, true, false, "energized_smelter", "smelting"),
        COMBINING(Mode.TIMED, 200, "combiner", 50, 5, true, false, "combiner", "combining"),
        SAWING(Mode.TIMED, 200, "precisionSawmill", 50, 5, true, false, "precision_sawmill", "sawing"),
        COMPRESSING(Mode.TIMED, 200, "osmiumCompressor", 100, 15, true, false, "osmium_compressor", "compressing"),
        PURIFYING(Mode.TIMED, 200, "purificationChamber", 200, 10, true, true, "purification_chamber", "purifying"),
        INJECTING(Mode.TIMED, 200, "chemicalInjectionChamber", 400, 15, true, true, "chemical_injection_chamber",
            "injecting"),
        INFUSING(Mode.TIMED, 200, "metallurgicInfuser", 50, 5, true, false, "metallurgic_infuser",
            "metallurgic_infusing"),
        REACTION(Mode.TIMED, 0, "pressurizedReactionBase", 5, 2, false, false, "pressurized_reaction_chamber",
            "reaction"),
        NUCLEOSYNTHESIZING(Mode.FIXED, 0, "antiprotonicNucleosynthesizer", 100000, 15, false, false,
            "antiprotonic_nucleosynthesizer", "nucleosynthesizing"),
        CRYSTALLIZING(Mode.TIMED, 200, "chemicalCrystallizer", 400, 15, false, false, "chemical_crystallizer",
            "crystallizing"),
        DISSOLUTION(Mode.TIMED, 100, "chemicalDissolutionChamber", 400, 16, false, true,
            "chemical_dissolution_chamber", "dissolution"),
        OXIDIZING(Mode.TIMED, 100, "chemicalOxidizer", 200, 15, false, false, "chemical_oxidizer", "oxidizing"),
        PIGMENT_EXTRACTING(Mode.TIMED, 100, "pigmentExtractor", 200, 5, false, false, "pigment_extractor",
            "pigment_extracting"),
        PAINTING(Mode.TIMED, 200, "paintingMachine", 100, 5, false, false, "painting_machine", "painting"),
        LIQUIFYING(Mode.TIMED, 100, "nutritionalLiquifier", 200, 8, false, false, "nutritional_liquifier"),
        CHEMICAL_INFUSING(Mode.PER_TICK, 1, "chemicalInfuser", 200, 15, false, false, "chemical_infuser",
            "chemical_infusing"),
        PIGMENT_MIXING(Mode.PER_TICK, 1, "pigmentMixer", 200, 5, false, false, "pigment_mixer", "pigment_mixing"),
        WASHING(Mode.PER_TICK, 1, "chemicalWasher", 200, 5, false, false, "chemical_washer", "washing"),
        ROTARY(Mode.PER_TICK, 1, "rotaryCondensentrator", 50, 2, false, false, "condensentrating",
            "decondensentrating"),
        CENTRIFUGING(Mode.PER_TICK, 1, "isotopicCentrifuge", 200, 8, false, false, "isotopic_centrifuge",
            "centrifuging"),
        /** Its draw is not in the usage config: twice a unit of hydrogen's energy, times the recipe's factor. */
        SEPARATING(Mode.SEPARATOR, 1, null, 0, 0, false, false, "electrolytic_separator", "separating"),
        SPS(Mode.OPEN, 0, null, 0, 0, false, false, "sps_casing"),
        ENERGY_CONVERSION(Mode.OPEN, 0, null, 0, 0, false, false, "energy_conversion");

        private final Mode mode;
        private final int ticks;
        @Nullable
        private final String usage;
        private final double joules, fe;
        private final boolean factory, chemical;
        private final String[] uids;

        Machine(final Mode mode, final int ticks, @Nullable final String usage, final double joules, final double fe,
            final boolean factory, final boolean chemical, final String... uids) {
            this.mode = mode;
            this.ticks = ticks;
            this.usage = usage;
            this.joules = joules;
            this.fe = fe;
            this.factory = factory;
            this.chemical = chemical;
            this.uids = uids;
        }

        private String profile() {
            return NAMESPACE + name().toLowerCase(Locale.ROOT);
        }

        @Nullable
        private static Machine of(final String uid) {
            if (!uid.startsWith(NAMESPACE)) return null;
            final String path = uid.substring(NAMESPACE.length());
            for (final Machine machine : values())
                for (final String own : machine.uids) if (own.equals(path)) return machine;
            return null;
        }

        private static Machine ofProfile(final String id) {
            String name = id;
            for (final String end : new String[] { ONCE, POWERED })
                if (name.endsWith(end)) name = name.substring(0, name.length() - end.length());
            return valueOf(
                name.substring(NAMESPACE.length())
                    .toUpperCase(Locale.ROOT));
        }
    }

    @Override
    public boolean takes(final String uid) {
        return Machine.of(uid) != null;
    }

    @Override
    public void register() {
        for (final Machine machine : Machine.values()) {
            add(machine, machine.profile(), machine.chemical);
            if (machine.chemical) add(machine, machine.profile() + ONCE, false);
        }
        add(Machine.SEPARATING, Machine.SEPARATING.profile() + POWERED, false);
    }

    private static void add(final Machine machine, final String id, final boolean chemical) {
        final MachineProfile.Builder profile = profile(id, "Mekanism", Energy.Unit.FE);
        if (machine.mode == Mode.TIMED || machine.mode == Mode.PER_TICK || machine.mode == Mode.SEPARATOR)
            upgrade(profile, SPEED_UPGRADES, "S", most("SPEED"));
        if (saves(machine, id)) upgrade(profile, ENERGY_UPGRADES, "E", most("ENERGY"));
        if (chemical) upgrade(profile, CHEMICAL_UPGRADES, "C", most("CHEMICAL"));
        if (machine.factory) profile.setting(
            SettingDef.enumDef(
                FACTORY,
                TIERS.get(0),
                TIERS,
                (v, c) -> TIERS.indexOf(v) > 0 ? "\u2225" + SLOTS[TIERS.indexOf(v)] : null)
                .withVisibility((ctx, s) -> MachineProfile.getInt(s, CHOSEN_FACTORY, 0) == 0));
        MachineProfileRegistry.register(profile.build());
    }

    private static void upgrade(final MachineProfile.Builder profile, final String key, final String letter,
        final int most) {
        profile.setting(SettingDef.intDef(key, 0, 0, most, (v, c) -> v > 0 ? letter + v : null));
    }

    /** Whether energy upgrades change the draw of a craft on this profile. */
    private static boolean saves(final Machine machine, final String id) {
        return machine.mode == Mode.TIMED || machine.mode == Mode.PER_TICK || id.endsWith(POWERED);
    }

    /** The mod's limit for upgrades of a kind. 1.20.1 has no {@code CHEMICAL} upgrade and holds eight of the others. */
    private static int most(final String upgrade) {
        return (int) Reflect.number(staticField("mekanism.api.Upgrade", upgrade), "getMax", UPGRADES);
    }

    /** Whether this is Version Locked, the one build whose slots hold more than eight, with its linear multipliers. */
    private static boolean linear() {
        return most("SPEED") > UPGRADES;
    }

    /** The tier of a factory block from its card name, "item:mekanism:elite_smelting_factory:0"; 0 for any other. */
    private static int factoryTier(@Nullable final String name) {
        if (name == null || !name.contains("_factory:")) return 0;
        for (int i = 1; i < TIERS.size(); i++)
            if (name.startsWith("item:" + NAMESPACE + TIERS.get(i)
                .toLowerCase(Locale.ROOT) + "_")) return i;
        return 0;
    }

    /** The plain machine first, so a new card starts on it. */
    @Override
    public int rank(final String uid, final ItemStack catalyst) {
        return factoryTier(CardDefaults.itemKey(catalyst));
    }

    @Override
    public Numbers read(final Node node, final ModRecipeHandler<?> page, final int number) {
        final Machine machine = Machine.of(page.uid());
        final Object recipe = page.raw(number);
        // Into the map itself: setInt would read the card again.
        if (machine.factory) node.machineConfig.settings.put(CHOSEN_FACTORY, factoryTier(node.machineName));
        final Object general = section("general");
        final Api api = api(general);
        final double rate = joulesPerFe(api, general);

        if (machine == Machine.SPS) {
            // Every unit fed in costs the same energy, however long it takes to arrive.
            double fed = 0;
            for (final Port<?> port : node.inputs)
                if (port.getValue() instanceof final FluidStack stack) fed += stack.amount;
            if (fed > 0) node.inputs
                .add(energy(fed * value(general, "spsEnergyPerInput", 1_000_000) / rate, Energy.Unit.FE));
        }
        if (machine == Machine.ENERGY_CONVERSION) {
            // An item drained for its energy: the page has no output slot.
            final double made = first(Reflect.get(recipe, "getOutputDefinition"));
            if (made > 0) node.outputs.add(energy(made / rate, Energy.Unit.FE));
        }
        if (machine.mode == Mode.OPEN) return new Numbers(machine.profile(), 0, 0, 0, Energy.Unit.FE);

        final int ticks = machine.ticks > 0 ? machine.ticks : (int) Reflect.number(recipe, "getDuration", 0);
        double joules;
        if (machine == Machine.SEPARATING) {
            joules = 2 * hydrogenEnergy(api, general) * Reflect.number(recipe, "getEnergyMultiplier", 1);
        } else {
            joules = usage(api, machine);
            // The recipe's "energy required" is added to every tick, not paid once a craft.
            if (machine == Machine.REACTION) joules += Reflect.number(recipe, "getEnergyRequired", 0);
        }
        if (machine == Machine.SAWING) secondary(node.outputs, Reflect.number(recipe, "getSecondaryChance", 1));

        // 1.20.1 has no such method and always uses the chemical every tick.
        final boolean once = machine.chemical && Boolean.FALSE.equals(Reflect.get(recipe, "perTickUsage"));
        String id = once ? machine.profile() + ONCE : machine.profile();
        if (machine == Machine.SEPARATING && linear() && !holds(node.outputs, "mekanism:hydrogen")) id += POWERED;
        return new Numbers(id, ticks, joules / rate, 0, Energy.Unit.FE);
    }

    @Override
    public EffectResult effect(final Numbers numbers, final Map<String, Object> settings) {
        final int base = ticks(numbers, settings);
        final Machine machine = Machine.ofProfile(numbers.profile());
        if (base <= 0 || machine.mode == Mode.OPEN) return super.effect(numbers, settings);

        final Object general = section("general");
        final Api api = api(general);
        final double rate = joulesPerFe(api, general);
        final double multiplier = value(general, "maxUpgradeMultiplier", 10);
        final boolean linear = linear();
        final int speed = machine.mode == Mode.FIXED ? 0 : level(settings, SPEED_UPGRADES, "SPEED");
        // Version Locked only: what the speed upgrades multiply the pace by.
        final double faster = 1 + 0.5 * speed;

        // The draw of one craft, rounded as the game rounds it, in the mod's own unit.
        double draw = Math.rint(numbers.energy() * rate * 1e6) / 1e6;
        if (saves(machine, numbers.profile())) {
            final int energy = level(settings, ENERGY_UPGRADES, "ENERGY");
            if (linear) draw = draw * faster / (1 + 0.5 * energy);
            else draw *= Math.pow(multiplier, 2 * speed / (double) UPGRADES - energy / (double) UPGRADES);
            if (api != Api.FIRST) draw = Math.ceil(draw);
            // The unofficial 1.20.1 Fabric build keeps whole joules and drops the fraction.
            else if (staticField(CONFIG, "COMMON") != null) draw = Math.floor(draw);
        }

        int ticks = base, crafts = 1;
        if (machine.mode == Mode.TIMED) {
            final double exact = linear ? base / faster : base * Math.pow(multiplier, -(speed / (double) UPGRADES));
            ticks = Math.max(1, (int) exact);
            // From 1.21.1 a craft under a tick runs several times a tick.
            if (exact < 1 && api != Api.FIRST) crafts = (int) Math.max(1, 1 / exact);
        } else if (machine.mode != Mode.FIXED) {
            crafts = linear ? (int) faster : 1 << speed;
        }
        if (machine.factory) {
            final int chosen = MachineProfile.getInt(settings, CHOSEN_FACTORY, 0);
            crafts *= SLOTS[chosen > 0 ? chosen
                : Math.max(0, TIERS.indexOf(MachineProfile.getString(settings, FACTORY, TIERS.get(0))))];
        }

        final EffectResult result = new EffectResult(0, 0, crafts).exact(ticks, draw * crafts / rate);
        if (!machine.chemical || numbers.profile()
            .endsWith(ONCE)) return result;
        // The second input is the chemical, listed for an unupgraded craft.
        final int chemical = level(settings, CHEMICAL_UPGRADES, "CHEMICAL");
        final double used;
        if (!linear) used = Math.pow(multiplier, (speed - chemical) / (double) UPGRADES);
        else {
            // Version Locked draws this many times the recipe's amount a tick, on average, for each tick of the craft,
            // so speed upgrades cost next to no extra. With randomizedConsumption off, purification and injection take
            // a fixed total a craft, which speed upgrades do raise.
            final double saving = 1 + 0.5 * chemical;
            used = machine != Machine.DISSOLUTION && !randomized() ? Math.round(base * faster / saving) / (double) base
                : ticks * (faster / saving) / base;
        }
        return result.multipliers(new double[] { 1, used }, null);
    }

    private static int level(final Map<String, Object> settings, final String key, final String upgrade) {
        return Math.max(0, Math.min(most(upgrade), MachineProfile.getInt(settings, key, 0)));
    }

    /** The {@code randomizedConsumption} config, on by default. */
    private static boolean randomized() {
        return !Boolean.FALSE.equals(Reflect.get(Reflect.get(section("usage"), "randomizedConsumption"), "get"));
    }

    /** Whether one of these ports is the chemical of this registry name. */
    private static boolean holds(final List<Port<?>> ports, final String chemical) {
        for (final Port<?> port : ports) if (port.getValue() instanceof final FluidStack stack && stack.getFluid()
            .getName()
            .endsWith("/" + chemical)) return true;
        return false;
    }

    /** The sawmill's second item comes out only some of the time: it is the last item on the card. */
    private static void secondary(final List<Port<?>> outputs, final double chance) {
        if (chance <= 0 || chance >= 1) return;
        for (int i = outputs.size() - 1; i >= 0; i--) if (outputs.get(i)
            .getValue() instanceof ItemStack) {
                outputs.get(i)
                    .setChance((float) chance);
                return;
            }
    }

    private static Api api(final Object general) {
        if (Reflect.get(general, "FROM_H2") != null) return Api.FIRST;
        return Reflect.get(general, "forgeConversionRate") != null ? Api.SECOND : Api.THIRD;
    }

    private static double joulesPerFe(final Api api, final Object general) {
        if (api == Api.THIRD) return 1;
        final double rate = value(general, "forgeConversionRate", 2.5);
        return rate > 0 ? rate : 2.5;
    }

    private static double usage(final Api api, final Machine machine) {
        final Object usage = section("usage");
        String name = machine.usage;
        if (machine == Machine.OXIDIZING && Reflect.get(usage, name) == null) name = "oxidationChamber";
        return value(usage, name, api == Api.THIRD ? machine.fe : machine.joules);
    }

    private static double hydrogenEnergy(final Api api, final Object general) {
        if (api == Api.FIRST) return value(general, "FROM_H2", 200);
        for (final String type : new String[] { "mekanism.common.util.ChemicalUtil",
            "mekanism.common.util.ChemicalUtils" }) {
            try {
                if (Class.forName(type)
                    .getMethod("hydrogenEnergyDensity")
                    .invoke(null) instanceof final Number n && n.doubleValue() > 0) return n.doubleValue();
            } catch (final ReflectiveOperationException | RuntimeException | LinkageError ignored) {}
        }
        return api == Api.THIRD ? 2 : 200;
    }

    /** A part of the config. The 1.20.1 Fabric build keeps its parts in one {@code COMMON} object. */
    private static Object section(final String name) {
        final Object common = staticField(CONFIG, "COMMON");
        return common != null ? Reflect.get(common, name) : staticField(CONFIG, name);
    }

    /** A config number: a plain field, or a cached value's {@code get()}. The fallback while it is not loaded. */
    private static double value(final Object section, final String name, final double fallback) {
        final Object value = Reflect.get(section, name);
        return value instanceof final Number n ? n.doubleValue() : Reflect.number(value, "get", fallback);
    }

    private static Object staticField(final String type, final String name) {
        try {
            return Class.forName(type)
                .getField(name)
                .get(null);
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** The first number of a list or an array, 0 when there is none. */
    private static double first(final Object values) {
        Object value = null;
        if (values instanceof final List<?> list) value = list.isEmpty() ? null : list.get(0);
        else if (values != null && values.getClass()
            .isArray() && Array.getLength(values) > 0) value = Array.get(values, 0);
        return value instanceof final Number n ? n.doubleValue() : 0;
    }
}
