package com.gtnhplanner.data.provider.mods;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;

import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;

import com.gtnhplanner.api.RecipePropertyAPI;
import com.gtnhplanner.compat.jei.ModRecipeHandler;
import com.gtnhplanner.compat.mc.Fluid;
import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.Item;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.nei.PositionedStack;
import com.gtnhplanner.data.MachineProfile;
import com.gtnhplanner.data.MachineProfileRegistry;
import com.gtnhplanner.data.SettingDef;
import com.gtnhplanner.data.effect.EffectResult;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.flowchart.Port;
import com.gtnhplanner.power.Energy;

/**
 * Botania ({@code vazkii.botania}, 1.20.1) and its unofficial port Botania Revived ({@code velrondevs.botania},
 * 1.21.1 and 26.1.2). A recipe's mana is an input port, per craft. The port reads its flower and spark numbers from
 * its config; the original has them as constants.
 */
public final class BotaniaReader extends ModReader {

    private static final String MANA_POOL = "botania:mana_pool", RUNIC_ALTAR = "botania:runic_altar",
        PETALS = "botania:petals", ELVEN_TRADE = "botania:elven_trade", BREWERY = "botania:brewery",
        PURE_DAISY = "botania:pure_daisy", TERRA_PLATE = "botania:terra_plate", ORECHID = "botania:orechid",
        ORECHID_IGNEM = "botania:orechid_ignem", MARIMORPHOSIS = "botania:marimorphosis",
        SUFFUSION = "botania:tree_suffusion";

    private static final Set<String> CATEGORIES = Set.of(
        MANA_POOL,
        RUNIC_ALTAR,
        PETALS,
        ELVEN_TRADE,
        BREWERY,
        PURE_DAISY,
        TERRA_PLATE,
        ORECHID,
        ORECHID_IGNEM,
        MARIMORPHOSIS,
        SUFFUSION);

    /** Run by a flower, which enchanted soil ticks twice as often. */
    private static final Set<String> FLOWERS = Set.of(PURE_DAISY, ORECHID, ORECHID_IGNEM, MARIMORPHOSIS);

    /** Filled by sparks, each carrying so much a tick. */
    private static final Set<String> SPARKED = Set.of(TERRA_PLATE, SUFFUSION);

    private static final String SOIL = "botania_enchanted_soil", BLOCKS = "botania_daisy_blocks",
        SPARKS = "botania_sparks", BIOME = "botania_biome", CONTAINER = "botania_container";

    /** What the brewery fills, in JEI's order: the setting's values, and their items. */
    private static final List<String> CONTAINERS = List.of("Vial", "Flask", "Incense Stick", "Blood Pendant"),
        CONTAINER_ITEMS = List
            .of("botania:vial", "botania:flask", "botania:incense_stick", "botania:blood_pendant");

    /** Every container of each brewery slot that {@link #fill} cut down to one. */
    private final Map<PositionedStack, ItemStack[]> containers = new WeakHashMap<>();

    @Override
    public boolean takes(final String uid) {
        return CATEGORIES.contains(uid);
    }

    @Override
    public void register() {
        for (final String uid : CATEGORIES) {
            if (uid.equals(BREWERY)) {
                breweryProfiles();
                continue;
            }
            final MachineProfile.Builder profile = profile(uid, "Botania", Energy.Unit.MANA);
            if (FLOWERS.contains(uid)) profile.setting(SettingDef.boolDef(SOIL, false, (v, c) -> v ? "ES" : null));
            if (uid.equals(PURE_DAISY))
                profile.setting(SettingDef.intDef(BLOCKS, 8, 1, 8, (v, c) -> v < 8 ? "B" + v : null));
            if (SPARKED.contains(uid))
                profile.setting(SettingDef.intDef(SPARKS, 1, 1, 64, (v, c) -> v > 1 ? "Sp" + v : null));
            if (uid.equals(MARIMORPHOSIS))
                profile.setting(SettingDef.boolDef(BIOME, false, (v, c) -> v ? "Bio" : null));
            MachineProfileRegistry.register(profile.build());
        }
    }

    /** Every brew fills a vial and a flask, some an incense stick or a pendant too: one profile for each set. */
    private static void breweryProfiles() {
        for (int extra = 0; extra < 4; extra++) {
            final List<String> titles = new ArrayList<>(CONTAINERS.subList(0, 2));
            if ((extra & 1) != 0) titles.add(CONTAINERS.get(2));
            if ((extra & 2) != 0) titles.add(CONTAINERS.get(3));
            MachineProfileRegistry.register(
                profile(BREWERY + "_" + extra, "Botania", Energy.Unit.MANA)
                    .setting(
                        SettingDef.enumDef(
                            CONTAINER,
                            CONTAINERS.get(0),
                            titles,
                            (v, c) -> CONTAINERS.get(0)
                                .equals(v) ? null : v))
                    .build());
        }
    }

    @Override
    public Numbers read(final Node node, final ModRecipeHandler<?> page, final int number) {
        final Object recipe = page.raw(number);
        final String uid = page.uid();
        final boolean port = type("velrondevs.botania.xplat.BotaniaConfig") != null;
        final String root = port ? "velrondevs.botania" : "vazkii.botania";
        // The original has a class of the same name, without these numbers.
        final Object config = port ? call(type(root + ".xplat.BotaniaConfig"), null, "common") : null;
        int ticks = 0, mana = 0;
        String profile = uid;
        switch (uid) {
            case MANA_POOL -> {
                mana = whole(recipe, "getManaToConsume");
                ticks = 1; // one item of a thrown stack a tick
            }
            case RUNIC_ALTAR -> {
                mana = whole(recipe, "getManaUsage");
                ticks = 60; // the altar's cooldown after a craft
                if (!Boolean.FALSE.equals(Reflect.get(recipe, "returnsRunes"))) dropRunes(node.inputs, root);
            }
            case PETALS -> water(node.inputs);
            case ELVEN_TRADE -> {
                final Object cost = constant(type(root + ".common.block.block_entity.AlfheimPortalBlockEntity"),
                    "MANA_COST");
                mana = cost instanceof final Number n ? n.intValue() : 500;
                ticks = 4; // the portal's wait between trades
            }
            case BREWERY -> {
                profile = fill(node, page, number);
                mana = brewCost(node.inputs, recipe, root);
            }
            // The flower visits one of its eight neighbours a tick, and each block takes getTime() visits.
            case PURE_DAISY -> ticks = (int) Reflect.number(recipe, "getTime", 150) * 8;
            case TERRA_PLATE -> {
                mana = whole(recipe, "getMana");
                ticks = sparkTicks(config, mana, Integer.MAX_VALUE);
            }
            case SUFFUSION -> {
                mana = whole(recipe, "getMana");
                final int throttle = (int) Reflect.number(recipe, "getThrottle", -1);
                ticks = sparkTicks(config, mana, throttle > 0 ? throttle : Integer.MAX_VALUE);
                sapling(node.inputs, root);
            }
            case ORECHID, ORECHID_IGNEM, MARIMORPHOSIS -> {
                // Garden of Glass changes the original's costs and delays.
                final boolean glass = gardenOfGlass(root);
                if (uid.equals(MARIMORPHOSIS)) {
                    mana = port ? configured(config, "marimorphosisCost", 25) : 12;
                    // Named "interval" on 1.21.1 and "delay" on 26.1.2.
                    ticks = port
                        ? configured(config, "marimorphosisDelay", configured(config, "marimorphosisInterval", 10))
                        : 2;
                } else {
                    ticks = glass ? 2 : 100;
                    if (uid.equals(ORECHID_IGNEM)) mana = port ? configured(config, "orechidIgnemCost", 120) : 20000;
                    else {
                        mana = port ? configured(config, "orechidCost", 100) : 17500;
                        // The 1.21.1 port only swaps in the skyblock cost while its config holds the original's.
                        if (glass && (!port || mana == 17500 || call(config, "marimorphosisDelay") != null)) mana = 700;
                    }
                }
                final double chance = chance(
                    page,
                    recipe,
                    uid.equals(MARIMORPHOSIS) && MachineProfile.getBool(node.machineConfig.settings, BIOME, false));
                if (chance >= 0) for (final Port<?> output : node.outputs) output.setChance((float) chance);
            }
            default -> {}
        }
        if (mana > 0) node.inputs.add(energy(mana, Energy.Unit.MANA));
        return new Numbers(profile, ticks, 0, 0, Energy.Unit.MANA);
    }

    @Override
    public EffectResult effect(final Numbers numbers, final Map<String, Object> settings) {
        double ticks = ticks(numbers, settings);
        if (ticks <= 0) return new EffectResult(0, 0, 1);
        final String uid = numbers.profile();
        final int parallel = uid.equals(PURE_DAISY)
            ? Math.max(1, Math.min(8, MachineProfile.getInt(settings, BLOCKS, 8)))
            : 1;
        if (FLOWERS.contains(uid) && MachineProfile.getBool(settings, SOIL, false)) ticks /= 2;
        if (SPARKED.contains(uid)) ticks /= Math.max(1, MachineProfile.getInt(settings, SPARKS, 1));
        return new EffectResult(0, 0, parallel).exact(Math.max(1, ticks), 0);
    }

    /**
     * Ticks one spark takes to carry the mana: 1000 a tick, or the port's batch every 20 ticks, and never more at once
     * than the receiver takes.
     */
    private static int sparkTicks(final Object config, final int mana, final int most) {
        final boolean batch = Boolean.TRUE.equals(call(config, "sparkBatchTransfer"));
        final int rate = batch ? configured(config, "sparkBatchAmount", 20000) : 1000;
        final int each = Math.max(1, Math.min(rate, most));
        return (int) Math.min(Integer.MAX_VALUE, (mana + (long) each - 1) / each * (batch ? 20 : 1));
    }

    /** The altar gives its runes back. */
    private static void dropRunes(final List<Port<?>> inputs, final String root) {
        final Class<?> rune = type(root + ".common.item.material.RuneItem");
        if (rune == null) return;
        inputs.removeIf(
            p -> p.getValue() instanceof final ItemStack stack && rune.isInstance(
                stack.getItem()
                    .vanilla()));
    }

    /** JEI shows the apothecary's water as a bucket; a craft takes the water and no bucket. */
    private static void water(final List<Port<?>> inputs) {
        for (int i = 0; i < inputs.size(); i++) if (inputs.get(i)
            .getValue() instanceof final ItemStack stack && stack.getItem()
                .vanilla() == Items.WATER_BUCKET)
            inputs.set(i, new Port<>(RecipePropertyAPI.FLUID, new FluidStack(Fluid.of(Fluids.WATER), 1000), 1f));
    }

    /** The suffuser turns the sapling into its product, though JEI shows it as the station. */
    private static void sapling(final List<Port<?>> inputs, final String root) {
        final Object sapling = constant(type(root + ".module.botaniaextras.BotaniaExtrasWoods"), "sapling");
        if (!(sapling instanceof final Block block)) return;
        final ItemStack stack = ItemStack.of(new net.minecraft.world.item.ItemStack(block));
        if (stack != null) inputs.add(new Port<>(RecipePropertyAPI.ITEM, stack, 1f));
    }

    /**
     * Puts the chosen container on the card with what it comes out as, and returns the card's profile. JEI lists the
     * containers in one input slot and their results in the output slot, in the same order. The input slot is cut to
     * one item, because a pick there would change neither the output nor the mana; the setting picks instead.
     */
    private String fill(final Node node, final ModRecipeHandler<?> page, final int number) {
        final List<PositionedStack> slots = page.getIngredientStacks(number);
        ItemStack[] all = null;
        for (int i = 0; i < slots.size(); i++) {
            PositionedStack slot = slots.get(i);
            if (slot.items.length > 1 && CONTAINER_ITEMS.get(0)
                .equals(id(slot.items[0]))) {
                final PositionedStack one = new PositionedStack(new ItemStack[] { slot.items[0] });
                containers.put(one, slot.items);
                slots.set(i, slot = one);
            }
            if (all == null) all = containers.get(slot);
        }
        final PositionedStack result = page.getResultStack(number);
        if (all == null || result == null || result.items.length != all.length) return BREWERY + "_0";

        final String want = MachineProfile.getString(node.machineConfig.settings, CONTAINER, CONTAINERS.get(0));
        int extra = 0, chosen = 0;
        for (int i = 0; i < all.length; i++) {
            final int kind = CONTAINER_ITEMS.indexOf(id(all[i]));
            if (kind >= 2) extra |= 1 << kind - 2;
            if (kind >= 0 && CONTAINERS.get(kind)
                .equals(want)) chosen = i;
        }
        // A group's host may hand down a container this brew does not fill: show the one that is counted.
        final String title = CONTAINERS.get(Math.max(0, CONTAINER_ITEMS.indexOf(id(all[chosen]))));
        node.machineConfig.settings.computeIfPresent(CONTAINER, (key, value) -> title);
        if (chosen > 0) {
            swap(node.inputs, all[0], all[chosen]);
            swap(node.outputs, result.items[0], result.items[chosen]);
        }
        return BREWERY + "_" + extra;
    }

    private static String id(final ItemStack stack) {
        return String.valueOf(Item.itemRegistry.getNameForObject(stack.getItem()));
    }

    private static void swap(final List<Port<?>> ports, final ItemStack from, final ItemStack to) {
        for (int i = 0; i < ports.size(); i++) if (ports.get(i)
            .getValue() instanceof final ItemStack stack && stack.getItem() == from.getItem()) {
                ports.set(i, new Port<>(RecipePropertyAPI.ITEM, to.copy(), 1f));
                return;
            }
    }

    /** The mana for the container on the card: a flask takes twice a vial's, the incense stick and pendant ten times. */
    private static int brewCost(final List<Port<?>> inputs, final Object recipe, final String root) {
        final Class<?> container = type(root + ".api.brew.BrewContainer");
        final Object brew = Reflect.get(recipe, "getBrew");
        if (container != null && brew != null) for (final Port<?> p : inputs) {
            if (!(p.getValue() instanceof final ItemStack stack)) continue;
            final Object item = stack.getItem()
                .vanilla();
            if (!container.isInstance(item)) continue;
            for (final Method method : container.getMethods()) {
                if (!method.getName()
                    .equals("getManaCost") || method.getParameterCount() != 2) continue;
                try {
                    if (method.invoke(item, brew, stack.vanilla()) instanceof final Number cost) return cost.intValue();
                } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
                    return whole(recipe, "getManaUsage");
                }
            }
        }
        return whole(recipe, "getManaUsage");
    }

    /**
     * How often a flower's conversion gives this recipe's block: its weight out of every recipe's that takes the same
     * block. Marimorphosis adds a bonus in the stone's own biomes. -1 when it cannot be told.
     */
    @SuppressWarnings("unchecked")
    private static double chance(final ModRecipeHandler<?> page, final Object recipe, final boolean inBiome) {
        if (!(Reflect.get(Reflect.get(recipe, "getInput"), "getDisplayed") instanceof final List<?> states)
            || states.isEmpty()) return -1;
        final Object state = states.get(0);
        final Object biomes = inBiome ? Reflect.get(recipe, "getBiomes") : null;
        double total = 0;
        for (final Object other : page.all()) {
            if (!(Reflect.get(other, "getInput") instanceof final Predicate<?> input)
                || !((Predicate<Object>) input).test(state)) continue;
            total += Reflect.number(other, "getWeight", 0);
            if (biomes != null && biomes.equals(Reflect.get(other, "getBiomes")))
                total += Reflect.number(other, "getWeightBonus", 0);
        }
        final double own = Reflect.number(recipe, "getWeight", 0)
            + (inBiome ? Reflect.number(recipe, "getWeightBonus", 0) : 0);
        return total > 0 ? own / total : -1;
    }

    private static boolean gardenOfGlass(final String root) {
        return Boolean.TRUE
            .equals(call(constant(type(root + ".xplat.XplatAbstractions"), "INSTANCE"), "gogLoaded"));
    }

    private static int whole(final Object recipe, final String name) {
        return (int) Reflect.number(recipe, name, 0);
    }

    /**
     * A number of the port's config. Its class has a field of the same name as each method (the unread setting), so
     * {@link Reflect} would find that instead.
     */
    private static int configured(final Object config, final String name, final int fallback) {
        return call(config, name) instanceof final Number n ? n.intValue() : fallback;
    }

    private static Object call(final Object target, final String name) {
        return target == null ? null : call(target.getClass(), target, name);
    }

    /** A public method without parameters; null when there is none or it fails. */
    private static Object call(final Class<?> type, final Object target, final String name) {
        if (type == null) return null;
        try {
            final Method method = type.getMethod(name);
            method.setAccessible(true);
            return method.invoke(target);
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** A public static field; null when there is none. */
    private static Object constant(final Class<?> type, final String name) {
        if (type == null) return null;
        try {
            return type.getField(name)
                .get(null);
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static Class<?> type(final String name) {
        try {
            return Class.forName(name, false, BotaniaReader.class.getClassLoader());
        } catch (final ClassNotFoundException | LinkageError e) {
            return null;
        }
    }
}
