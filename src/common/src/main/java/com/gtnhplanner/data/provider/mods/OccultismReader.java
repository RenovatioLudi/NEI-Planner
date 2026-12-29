package com.gtnhplanner.data.provider.mods;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import net.minecraft.world.item.crafting.Ingredient;

import com.gtnhplanner.ui.card.CardDefaults;
import com.gtnhplanner.compat.nei.RecipeCatalysts;
import com.gtnhplanner.compat.nei.PositionedStack;
import com.gtnhplanner.compat.jei.ModRecipeHandler;
import com.gtnhplanner.compat.mc.Item;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.data.MachineProfile;
import com.gtnhplanner.data.MachineProfileRegistry;
import com.gtnhplanner.data.SettingDef;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.flowchart.Port;
import com.gtnhplanner.power.Energy;

/**
 * Occultism's spirit jobs, rituals and Dimensional Mineshaft, and Theurgy's apparatus. The times and counts follow
 * the mods' own code and, where they have one, their config. Every setting is applied in {@link #read}, which runs
 * again when one changes. Spirit fire is instant and keeps the generic reader; so does the Dimensional Battlefield,
 * whose time and drops depend on the mob.
 */
public final class OccultismReader extends ModReader {

    /**
     * Neither mod draws power a tick. Mercury flux is Theurgy's; Occultism's cards use it too, as an amount unit puts
     * no empty draw on a card.
     */
    private static final Energy.Unit FLUX = Energy.Unit.FLUX;

    private static final String SPIRIT = "occultism_spirit", MINER = "occultism_miner";
    /** Set as a card is read: whether its machine already says the spirit or bowl, so the setting is not offered. */
    private static final String BY_MACHINE = "occultism_by_machine";
    //#if >=1.21.1
    private static final String BOWL = "occultism_bowl";
    private static final List<String> BOWLS = List.of("Golden", "Iesnium", "Chalice");
    //#endif

    private static final String CRUSHING = "occultism:crushing", CRYSTALLIZE = "occultism:crystallize",
        TRADE = "occultism:spirit_trade", MINE = "occultism:miner", RITUAL = "occultism:ritual";

    /** A crusher's or crystallizer's spirit, the tiers 1 to 4, with the config's defaults. */
    private enum Spirit {

        //#if >=1.21.1
        FOLIOT("Foliot", 2.0, 1.0, 1.0),
        DJINNI("Djinni", 1.0, 0.5, 1.5),
        AFRIT("Afrit", 0.5, 0.3, 2.0),
        MARID("Marid", 0.3, 0.1, 3.0);
        //#else
        FOLIOT("Foliot", 2.0, 1.0, 1.0),
        DJINNI("Djinni", 1.0, 0.5, 1.5),
        AFRIT("Afrit", 0.5, 0.3, 2.0),
        MARID("Marid", 0.2, 0.1, 3.0);
        //#endif

        private final String title;
        private final double crush, crystallize, output;

        Spirit(final String title, final double crush, final double crystallize, final double output) {
            this.title = title;
            this.crush = crush;
            this.crystallize = crystallize;
            this.output = output;
        }
    }

    /** A miner spirit's lamp: its item, its config section and the config's default mining time in ticks. */
    private enum Lamp {

        FOLIOT("Foliot", "miner_foliot_unspecialized", "minerFoliotUnspecialized", 400),
        DJINNI("Djinni", "miner_djinni_ores", "minerDjinniOres", 300),
        AFRIT("Afrit", "miner_afrit_deeps", "minerAfritDeeps", 200),
        MARID("Marid", "miner_marid_master", "minerMaridMaster", 100),
        ELDRITCH("Eldritch", "miner_ancient_eldritch", "minerAncientEldritch", 15);

        private final String title, item, config;
        private final int ticks;

        Lamp(final String title, final String item, final String config, final int ticks) {
            this.title = title;
            this.item = item;
            this.config = config;
            this.ticks = ticks;
        }
    }

    /** Theurgy's apparatus, by category. */
    private enum Apparatus {

        CALCINATION("Calcination Oven"),
        LIQUEFACTION("Liquefaction Cauldron"),
        DISTILLATION("Distiller"),
        INCUBATION("Incubator"),
        ACCUMULATION("Sal Ammoniac Accumulator"),
        REFORMATION("Reformation Array"),
        FERMENTATION("Fermentation Vat"),
        DIGESTION("Digestion Vat");

        private final String title;

        Apparatus(final String title) {
            this.title = title;
        }

        private String uid() {
            return "theurgy:" + name().toLowerCase(Locale.ROOT);
        }

        private static Apparatus of(final String uid) {
            for (final Apparatus apparatus : values()) if (apparatus.uid()
                .equals(uid)) return apparatus;
            return null;
        }
    }

    /** What the Reformation Array's page lists beside its sources and nothing uses up (inputs from 26.1 on). */
    private static final Set<String> ARRAY_PARTS = Set.of(
        "theurgy:sulfuric_flux_emitter",
        "theurgy:reformation_target_pedestal",
        "theurgy:reformation_source_pedestal",
        "theurgy:reformation_result_pedestal");

    /** The second word of the summoning of a spirit that works a machine's recipes, traders apart. */
    private static final Set<String> SPIRIT_JOBS = Set.of("crusher", "crystallizer", "smelter", "gambler");

    /**
     * A summoning that stands for a working spirit, as a card names it: "Foliot Crusher" for the item called "Ritual:
     * Summon Foliot Crusher". Null for any other machine.
     */
    public static String spiritName(final String itemKey) {
        final int at = itemKey.startsWith("item:occultism:") ? itemKey.indexOf("/summon_") : -1;
        if (at < 0) return null;
        final String[] words = itemKey.substring(at + "/summon_".length())
            .split(":")[0].split("_");
        if (words.length < 2 || !(SPIRIT_JOBS.contains(words[1]) || "trader".equals(words[words.length - 1])))
            return null;
        final StringBuilder name = new StringBuilder();
        for (final String word : words) {
            if (word.isEmpty()) continue;
            if (name.length() > 0) name.append(' ');
            name.append(Character.toUpperCase(word.charAt(0)))
                .append(word.substring(1));
        }
        return name.toString();
    }

    @Override
    public boolean takes(final String uid) {
        return uid.equals(CRUSHING) || uid.equals(CRYSTALLIZE)
            || uid.equals(TRADE)
            || uid.equals(MINE)
            || uid.equals(RITUAL)
            || Apparatus.of(uid) != null;
    }

    @Override
    public void register() {
        // A recipe allows a range of spirits: one profile a range, so the card offers no other.
        for (int min = 1; min <= 4; min++) for (int max = min; max <= 4; max++) {
            spiritProfile(CRUSHING, "Crusher spirit", min, max);
            spiritProfile(CRYSTALLIZE, "Crystallizer spirit", min, max);
        }
        // A miner recipe allows some of the lamps: one profile for each set.
        for (int lamps = 0; lamps < 1 << Lamp.values().length; lamps++) {
            final List<String> titles = new ArrayList<>();
            for (final Lamp lamp : Lamp.values()) if ((lamps & 1 << lamp.ordinal()) != 0) titles.add(lamp.title);
            final MachineProfile.Builder profile = profile(MINE + "_" + lamps, "Dimensional Mineshaft", FLUX);
            if (!titles.isEmpty())
                profile.setting(SettingDef.enumDef(MINER, titles.get(0), titles, (value, config) -> value));
            MachineProfileRegistry.register(profile.build());
        }
        MachineProfileRegistry.register(profile(TRADE, "Trader spirit", FLUX).build());
        final MachineProfile.Builder ritual = profile(RITUAL, "Ritual", FLUX);
        //#if >=1.21.1
        ritual.setting(SettingDef.enumDef(BOWL, BOWLS.get(0), BOWLS, (value, config) -> value)
            .withVisibility((ctx, s) -> MachineProfile.getInt(s, BY_MACHINE, 0) == 0));
        //#endif
        MachineProfileRegistry.register(ritual.build());
        for (final Apparatus apparatus : Apparatus.values())
            MachineProfileRegistry.register(profile(apparatus.uid(), apparatus.title, FLUX).build());
    }

    private static void spiritProfile(final String uid, final String name, final int min, final int max) {
        final List<String> titles = new ArrayList<>();
        for (int tier = min; tier <= max; tier++) titles.add(Spirit.values()[tier - 1].title);
        MachineProfileRegistry.register(
            profile(uid + "_" + min + "_" + max, name, FLUX)
                .setting(
                    SettingDef.enumDef(SPIRIT, titles.get(0), titles, (value, config) -> value)
                        .withVisibility((ctx, s) -> MachineProfile.getInt(s, BY_MACHINE, 0) == 0))
                .build());
    }

    /** The lowest spirit or bowl first, whatever order the mod listed them in: a new card takes the first. */
    @Override
    public int rank(final String uid, final ItemStack catalyst) {
        final String name = String.valueOf(Item.itemRegistry.getNameForObject(catalyst.getItem()));
        for (final Spirit spirit : Spirit.values())
            if (name.contains("summon_" + spirit.title.toLowerCase(Locale.ROOT) + "_")) return spirit.ordinal();
        return name.contains("chalice") ? 2 : name.contains("iesnium") ? 1 : 0;
    }

    @Override
    public Numbers read(final Node node, final ModRecipeHandler<?> page, final int number) {
        final Object recipe = page.raw(number);
        return switch (page.uid()) {
            case CRUSHING -> spiritJob(node, page, recipe, false);
            case CRYSTALLIZE -> spiritJob(node, page, recipe, true);
            case TRADE -> trade(node, page, recipe);
            case MINE -> mine(node, page, recipe);
            case RITUAL -> ritual(node, recipe);
            default -> apparatus(node, Apparatus.of(page.uid()), recipe);
        };
    }

    private static Numbers numbers(final String profile, final int ticks) {
        return new Numbers(profile, ticks, 0, 0, FLUX);
    }

    /** A crusher or crystallizer spirit: the tier sets the time and how much comes out. */
    private static Numbers spiritJob(final Node node, final ModRecipeHandler<?> page, final Object recipe,
        final boolean crystallize) {
        final int min = tier(recipe, "getMinTier", 1);
        final int max = Math.max(min, tier(recipe, "getMaxTier", 4));
        // The machine menu lists one summoning for each spirit, and the one chosen is the spirit.
        Spirit named = null;
        for (final Spirit each : Spirit.values())
            if (isOn(node, "summon_" + each.title.toLowerCase(Locale.ROOT) + "_")) named = each;
        final String chosen = named != null ? named.title
            : MachineProfile.getString(node.machineConfig.settings, SPIRIT, "");
        Spirit spirit = Spirit.values()[min - 1];
        for (final Spirit each : Spirit.values())
            if (each.title.equals(chosen)) spirit = Spirit.values()[Math.max(min, Math.min(max, each.ordinal() + 1)) - 1];
        // A group's host or the menu may hand down a spirit this recipe does not take: show the one that is counted.
        final String title = spirit.title;
        node.machineConfig.settings.put(BY_MACHINE, named != null ? 1 : 0);
        if (named == null) node.machineConfig.settings.computeIfPresent(SPIRIT, (key, value) -> title);
        else {
            node.machineConfig.settings.put(SPIRIT, title);
            if (named != spirit) choose(node, page, "summon_" + title.toLowerCase(Locale.ROOT) + "_");
        }

        final double time = Reflect.number(recipe, crystallize ? "getCrystallizeTime" : "getCrushingTime", 200);
        final boolean ignores = Boolean.TRUE.equals(
            Reflect.get(recipe, crystallize ? "getIgnoreCrystallizeMultiplier" : "getIgnoreCrushingMultiplier"));
        //#if >=1.21.1
        final String section = (crystallize ? "crystallizer" : "crusher") + spirit.title;
        final double speed = config(
            "SERVER_CONFIG",
            crystallize ? spirit.crystallize : spirit.crush,
            "spiritJobs",
            section,
            "timeMultiplier");
        final double yields = ignores ? 1
            : config("SERVER_CONFIG", spirit.output, "spiritJobs", section, "outputMultiplier");
        // Items a cycle takes at once.
        final int batch = (int) config("SERVER_CONFIG", 1, "spiritJobs", section, "operationCount");
        //#else
        final String section = "tier" + (spirit.ordinal() + 1) + "Crusher";
        final double speed = config("SERVER_CONFIG", spirit.crush, "spiritJobs", section + "TimeMultiplier");
        final double yields = ignores ? 1
            : config("SERVER_CONFIG", spirit.output, "spiritJobs", section + "OutputMultiplier");
        final int batch = 1;
        //#endif

        for (final Port<?> port : node.inputs)
            if (port.getValue() instanceof ItemStack) amount(port, port.amount() * batch);
        for (final Port<?> port : node.outputs) {
            if (!(port.getValue() instanceof ItemStack)) continue;
            //#if >=1.21.1
            // A fraction is rounded up or down by chance, so it counts in full.
            amount(port, port.amount() * yields * batch);
            //#else
            amount(port, (int) ((float) port.amount() * (float) yields));
            //#endif
        }
        // The job's timer ends the craft once it reaches the float product.
        final int ticks = (int) Math.ceil((float) time * (float) speed);
        return numbers((crystallize ? CRYSTALLIZE : CRUSHING) + "_" + min + "_" + max, ticks);
    }

    /** Whether the card's machine is a block or summoning with this in its id. */
    private static boolean isOn(final Node node, final String word) {
        return node.machineName != null && node.machineName.startsWith("item:occultism:")
            && node.machineName.contains(word);
    }

    /** Puts the card on the first machine of its page with this in its id. */
    private static void choose(final Node node, final ModRecipeHandler<?> page, final String word) {
        for (final PositionedStack s : RecipeCatalysts.getRecipeCatalysts(page)) {
            if (s == null || s.item == null) continue;
            final String key = CardDefaults.itemKey(s.item);
            if (!key.contains(word)) continue;
            node.machineName = key;
            return;
        }
    }

    private static int tier(final Object recipe, final String getter, final int unbounded) {
        final int tier = (int) Reflect.number(recipe, getter, -1);
        return tier < 0 ? unbounded : Math.max(1, Math.min(4, tier));
    }

    /** A trader spirit: a random one of the trader's results for the item, each item on its own. */
    private static Numbers trade(final Node node, final ModRecipeHandler<?> page, final Object recipe) {
        final String trader = String.valueOf(Reflect.get(recipe, "getTrader"));
        final String section;
        final int time, items;
        if (trader.contains("gambler")) {
            section = "traderGem";
            time = 200;
            items = 16;
        } else if (trader.contains("sapling")) {
            section = "traderSapling";
            time = 20;
            items = 1;
        } else {
            section = trader.contains("otherrock") ? "traderOtherrock"
                : trader.contains("otherstone") ? "traderOtherstone" : null;
            time = 10;
            items = 4;
        }
        // Another mod's trader has its own timer: the card asks for it.
        final int ticks = section == null ? 0
            : (int) config("SERVER_CONFIG", time, "spiritJobs", section, "operationTimer");
        final int batch = section == null ? 1
            : (int) config("SERVER_CONFIG", items, "spiritJobs", section, "operationCount");
        // The menu lists every trader on every trade: a card stays on the one whose trade it is.
        for (final String kind : new String[] { "gambler", "sapling", "otherrock", "otherstone" })
            if (trader.contains(kind) && isOn(node, "summon_") && !isOn(node, "_" + kind))
                choose(node, page, "_" + kind);

        final net.minecraft.world.item.ItemStack input = firstItem(node.inputs);
        double total = 0;
        if (input != null) for (final Object other : page.all()) {
            if (trader.equals(String.valueOf(Reflect.get(other, "getTrader"))) && accepts(other, input))
                total += weight(other);
        }
        final double weight = weight(recipe);
        for (final Port<?> port : node.outputs) {
            if (!(port.getValue() instanceof ItemStack)) continue;
            if (total > 0 && weight > 0) port.setChance((float) (weight / total));
            amount(port, port.amount() * batch);
        }
        for (final Port<?> port : node.inputs)
            if (port.getValue() instanceof ItemStack) amount(port, port.amount() * batch);
        return numbers(TRADE, ticks);
    }

    /**
     * The Dimensional Mineshaft: each roll picks among every recipe the lamp takes. The lamp only wears out, so it
     * is no input.
     */
    private static Numbers mine(final Node node, final ModRecipeHandler<?> page, final Object recipe) {
        int lamps = 0;
        for (final Lamp lamp : Lamp.values()) {
            final net.minecraft.world.item.ItemStack stack = stack(lamp);
            if (stack != null && accepts(recipe, stack)) lamps |= 1 << lamp.ordinal();
        }
        node.inputs.removeIf(port -> port.getValue() instanceof ItemStack);
        if (lamps == 0) return numbers(MINE + "_0", 0);

        final String chosen = MachineProfile.getString(node.machineConfig.settings, MINER, "");
        Lamp lamp = Lamp.values()[Integer.numberOfTrailingZeros(lamps)];
        for (final Lamp each : Lamp.values())
            if ((lamps & 1 << each.ordinal()) != 0 && each.title.equals(chosen)) lamp = each;
        final String title = lamp.title;
        node.machineConfig.settings.computeIfPresent(MINER, (key, value) -> title);

        //#if >=1.21.1
        final String holder = "STARTUP_CONFIG";
        //#else
        final String holder = "SERVER_CONFIG";
        //#endif
        final int ticks = (int) config(holder, lamp.ticks, "dimensionalMineshaft", lamp.config, "maxMiningTime");
        // Weighted rolls a cycle. A Silk Touch lamp may add more; enchantments are not counted.
        final int rolls = (int) config(holder, 1, "dimensionalMineshaft", lamp.config, "rollsPerOperation");
        // From 26.1 a lamp also multiplies what a roll gives; only the Eldritch one by default.
        //#if >=26.1.2
        final double yields = config(
            holder,
            lamp == Lamp.ELDRITCH ? 9 : 1,
            "dimensionalMineshaft",
            lamp.config,
            "outputMultiplier");
        //#else
        final double yields = 1;
        //#endif

        final net.minecraft.world.item.ItemStack mining = stack(lamp);
        double total = 0;
        for (final Object other : page.all()) if (accepts(other, mining)) total += weight(other);
        final double weight = weight(recipe);
        for (final Port<?> port : node.outputs) {
            if (!(port.getValue() instanceof ItemStack)) continue;
            if (total > 0 && weight > 0) port.setChance((float) (weight / total));
            amount(port, port.amount() * yields * rolls);
        }
        // The timer counts down to the rolls, and the next tick only sets it again.
        return numbers(MINE + "_" + lamps, ticks + 1);
    }

    private static net.minecraft.world.item.ItemStack stack(final Lamp lamp) {
        return Item.itemRegistry.getObject("occultism:" + lamp.item) instanceof final Item item
            ? new net.minecraft.world.item.ItemStack(item.vanilla())
            : null;
    }

    /**
     * A ritual: its time runs on the bowl; the activation item and the sacrificial bowls' items are used up, and the
     * page's first result is the one thing it gives.
     */
    private static Numbers ritual(final Node node, final Object recipe) {
        // From 26.1 the item to use is an input slot, the page's last; before, a catalyst slot.
        //#if >=26.1.2
        if (Boolean.TRUE.equals(Reflect.get(recipe, "requiresItemUse")) && !node.inputs.isEmpty())
            node.inputs.remove(node.inputs.size() - 1);
        //#endif
        // The rest of the outputs are the page's icons for the ritual and what it summons.
        final boolean[] first = { true };
        node.outputs.removeIf(port -> {
            if (!(port.getValue() instanceof ItemStack)) return false;
            final boolean icon = !first[0];
            first[0] = false;
            return icon;
        });

        final int steps = Math.max(1, (int) Reflect.number(recipe, "getDuration", 30));
        final double multiplier = config("SERVER_CONFIG", 1, "rituals", "ritualDurationMultiplier");
        // A golden bowl takes a step every 20 ticks, times the config's multiplier.
        int ticks = steps * Math.max(1, (int) (20 * multiplier));
        //#if >=1.21.1
        // The machine menu lists the bowls themselves: the one chosen is the bowl.
        final String named = isOn(node, "chalice") ? BOWLS.get(2)
            : isOn(node, "iesnium") ? BOWLS.get(1) : isOn(node, "golden") ? BOWLS.get(0) : null;
        node.machineConfig.settings.put(BY_MACHINE, named != null ? 1 : 0);
        if (named != null) node.machineConfig.settings.put(BOWL, named);
        final String bowl = MachineProfile.getString(node.machineConfig.settings, BOWL, BOWLS.get(0));
        if (bowl.equals(BOWLS.get(1))) ticks = multiplier < 0.2 ? steps : steps * Math.max(1, (int) (5 * multiplier));
        // A chalice jumps to the last step.
        else if (bowl.equals(BOWLS.get(2))) ticks = 1;
        //#endif
        return numbers(RITUAL, ticks);
    }

    /** Theurgy's apparatus take the recipe's time; the page's slots already hold the counts and fluid amounts. */
    private static Numbers apparatus(final Node node, final Apparatus apparatus, final Object recipe) {
        // The getter is getCalcinationTime and the like on 1.20.1 (getTime for two), getTime after, time on records.
        final String name = apparatus.name();
        double time = Reflect.number(recipe, "getTime", -1);
        if (time < 0) time = Reflect.number(recipe, "time", -1);
        if (time < 0) time = Reflect.number(
            recipe,
            "get" + name.charAt(0) + name.substring(1)
                .toLowerCase(Locale.ROOT) + "Time",
            0);

        if (apparatus == Apparatus.REFORMATION) {
            final boolean listed = node.inputs.removeIf(
                port -> port.getValue() instanceof final ItemStack stack
                    && ARRAY_PARTS.contains(Item.itemRegistry.getNameForObject(stack.getItem())));
            // Where the array's parts are inputs, so is the target sulfur, ahead of the sources.
            if (listed) for (int i = 0; i < node.inputs.size(); i++) {
                if (!(node.inputs.get(i)
                    .getValue() instanceof ItemStack)) continue;
                node.inputs.remove(i);
                break;
            }
            final double flux = Reflect.number(recipe, "getMercuryFlux", 0);
            if (flux > 0) node.inputs.add(energy(flux, FLUX));
        }
        return numbers(apparatus.uid(), (int) time);
    }

    /** Sets a port's amount a craft; a whole amount of items is its stack's count too. */
    private static void amount(final Port<?> port, final double amount) {
        if (port.getValue() instanceof final ItemStack stack && amount == Math.rint(amount))
            stack.stackSize = (int) amount;
        port.setExactAmount(amount);
    }

    private static net.minecraft.world.item.ItemStack firstItem(final List<Port<?>> ports) {
        for (final Port<?> port : ports)
            if (port.getValue() instanceof final ItemStack stack) return stack.vanilla();
        return null;
    }

    /** Whether a miner or trade recipe takes this item. */
    private static boolean accepts(final Object recipe, final net.minecraft.world.item.ItemStack stack) {
        //#if >=26.1.2
        return Reflect.get(recipe, "getIngredients") instanceof final List<?> list && !list.isEmpty()
            && list.get(0) instanceof final Ingredient ingredient
            && ingredient.test(stack);
        //#else
        if (!(recipe instanceof final net.minecraft.world.item.crafting.Recipe<?> vanilla)) return false;
        final List<Ingredient> list = vanilla.getIngredients();
        return !list.isEmpty() && list.get(0)
            .test(stack);
        //#endif
    }

    /** The weight of a miner or trade recipe's result. */
    private static double weight(final Object recipe) {
        Object result = Reflect.get(recipe, "getWeightedResult");
        // 1.20.1's miner recipes.
        if (result == null) result = Reflect.get(recipe, "getWeightedOutput");
        double weight = Reflect.number(result, "weight", -1);
        //#if <26.1.2
        if (weight < 0 && result instanceof final net.minecraft.util.random.WeightedEntry entry)
            weight = entry.getWeight()
                .asInt();
        //#endif
        return Math.max(0, weight);
    }

    /** A number from one of Occultism's configs, by the fields down to it; {@code missing} when it cannot be read. */
    private static double config(final String holder, final double missing, final String... path) {
        try {
            Object at = Class
                .forName("com.klikli_dev.occultism.Occultism", false, OccultismReader.class.getClassLoader())
                .getField(holder)
                .get(null);
            for (final String name : path) at = Reflect.get(at, name);
            return Reflect.number(at, "get", missing);
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            return missing;
        }
    }
}
