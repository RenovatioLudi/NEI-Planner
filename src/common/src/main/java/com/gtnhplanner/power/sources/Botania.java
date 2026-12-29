package com.gtnhplanner.power.sources;

import static com.gtnhplanner.power.sources.Helpers.formatAmount;
import static com.gtnhplanner.power.sources.Helpers.stat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.gtnhplanner.power.PowerGroup;
import com.gtnhplanner.power.PowerModel;
import com.gtnhplanner.power.PowerModel.Flow;
import com.gtnhplanner.power.PowerModel.Stat;
import com.gtnhplanner.power.PowerSetting;
import com.gtnhplanner.power.PowerSetting.Option;
import com.gtnhplanner.power.PowerSource;
import com.gtnhplanner.power.SettingsReader;

/**
 * Botania's generating flowers as cards: one card is one flower with a spreader keeping up. The numbers are the mod's
 * own ({@code common/block/flower/generating} in Botania 1.20.1; Botania Revived has the same ones). Only flowers with a
 * steady rate from something a plan can make have a card. Kept free of Minecraft classes, as
 * {@link Ntm} is.
 */
public final class Botania {

    /** Every flower card's source id is this and the flower's item id. It marks a card whose output is mana. */
    public static final String PREFIX = "botania_";

    public static boolean is(final String sourceId) {
        return sourceId != null && sourceId.startsWith(PREFIX);
    }

    /** The flow name of a flower's mana. */
    public static final String MANA = "Mana";

    private static final PowerSetting.Toggle SOIL = new PowerSetting.Toggle("soil", "Enchanted Soil", false);

    /** A furnace fuel and its burn time in ticks. */
    private record Fuel(String id, String name, int burn) {}

    private static final List<Fuel> FUELS = List.of(
        new Fuel("coal", "Coal", 1600),
        new Fuel("charcoal", "Charcoal", 1600),
        new Fuel("coal_block", "Block of Coal", 16_000),
        new Fuel("blaze_rod", "Blaze Rod", 2400),
        new Fuel("dried_kelp_block", "Dried Kelp Block", 4001),
        new Fuel("oak_log", "Oak Log", 300),
        new Fuel("oak_planks", "Oak Planks", 300),
        new Fuel("stick", "Stick", 100),
        new Fuel("bamboo", "Bamboo", 50));

    /** A food and its nutrition. */
    private record Food(String id, int nutrition) {}

    /** The Gourmaryllis rotation, best first: {@code n} foods in rotation are the first {@code n}. */
    private static final List<Food> FOODS = List.of(
        new Food("cooked_beef", 8),
        new Food("cooked_porkchop", 8),
        new Food("pumpkin_pie", 8),
        new Food("cooked_salmon", 6),
        new Food("golden_carrot", 6),
        new Food("cooked_mutton", 6),
        new Food("cooked_chicken", 6));

    /** The Gourmaryllis's streak multipliers, by how many other foods came since this one was last eaten. */
    private static final double[] STREAK = { 0, 1, 1.3, 1.5, 1.6, 1.7, 1.75, 1.8 };

    /** The Thermalily's cooldown is 400 ticks times 1 to 15, rolled with these weights. */
    private static final int[] COOLDOWN_WEIGHTS = { 10, 5, 3, 2, 1, 1, 3, 3, 3, 2, 1, 1, 1, 2, 2 };

    private static double cooldownTicks() {
        double sum = 0, total = 0;
        for (int i = 0; i < COOLDOWN_WEIGHTS.length; i++) {
            sum += (i + 1) * COOLDOWN_WEIGHTS[i];
            total += COOLDOWN_WEIGHTS[i];
        }
        return 400 * sum / total;
    }

    public static List<PowerSource> sources() {
        return List.of(
            endoflame(),
            hydroangeas(),
            thermalily(),
            gourmaryllis(),
            kekimurus(),
            munchdew(),
            entropinnyum());
    }

    private static PowerSource endoflame() {
        final List<Option> fuels = new ArrayList<>();
        for (final Fuel fuel : FUELS) fuels.add(new Option(fuel.id(), fuel.name()));
        return flower(
            "endoflame",
            "Endoflame",
            "Burns furnace fuel dropped beside it.",
            List.of(new PowerSetting.Select("fuel", "Fuel", fuels, "coal"), SOIL),
            read -> {
                final Fuel fuel = fuel(read.select("fuel"));
                final double speed = read.on(SOIL.id()) ? 2 : 1;
                // It burns a fuel for half its furnace time, three mana every other tick.
                final double ticks = Math.min(32_000, fuel.burn()) / 2.0;
                return model(
                    30 * speed,
                    List.of(Helpers.items("item:minecraft:" + fuel.id(), 20 / ticks * speed)),
                    stat("Mana per fuel", formatAmount(ticks * 1.5)));
            });
    }

    private static Fuel fuel(final String id) {
        for (final Fuel fuel : FUELS) if (fuel.id()
            .equals(id)) return fuel;
        return FUELS.get(0);
    }

    private static PowerSource hydroangeas() {
        return flower(
            "hydroangeas",
            "Hydroangeas",
            "Drinks water sources next to it, and wilts after an hour.",
            List.of(
                new PowerSetting.Select(
                    "water",
                    "Water",
                    List.of(new Option("infinite", "Infinite source"), new Option("placed", "Placed by the plan")),
                    "infinite"),
                new PowerSetting.Toggle("rain", "Raining on it", false)),
            read -> {
                // A source lasts 40 ticks and the next is taken a tick later; one mana every third tick (rain: second).
                final double mana = 40.0 / 41 / (read.on("rain") ? 2 : 3) * 20;
                final List<Flow> water = "placed".equals(read.select("water"))
                    ? List.of(Helpers.liters("fluid:water", 1000 * 20.0 / 41))
                    : List.of();
                return model(mana, water, stat("Wilts after", "1 h"));
            });
    }

    private static PowerSource thermalily() {
        return flower(
            "thermalily",
            "Thermalily",
            "Takes a lava source, then rests for a random time.",
            List.of(SOIL),
            read -> {
                final double speed = read.on(SOIL.id()) ? 2 : 1;
                // 600 ticks at 45 mana a lava source, then the rest; lava offered during the rest is wasted.
                final double seconds = (600 + cooldownTicks()) / 20 / speed;
                return model(
                    600 * 45 / seconds,
                    List.of(Helpers.liters("fluid:lava", 1000 / seconds)),
                    stat("Rest", "20 s to 5 min, " + formatAmount(cooldownTicks() / 20 / speed) + " s on average"),
                    stat("Lava", "only after the rest"));
            });
    }

    private static PowerSource gourmaryllis() {
        return flower(
            "gourmaryllis",
            "Gourmaryllis",
            "Eats food; different foods in turn give a bonus.",
            List.of(new PowerSetting.Number("foods", "Foods in turn", 2, 7, 1, 7), SOIL),
            read -> {
                final int count = (int) Math.round(read.number("foods"));
                final double speed = read.on(SOIL.id()) ? 2 : 1;
                // The flower remembers six foods: in a turn of up to six, each was last eaten count - 1 foods ago, and a
                // seventh counts as new.
                final double streak = STREAK[count == STREAK.length - 1 ? count : count - 1];
                long mana = 0;
                int ticks = 0;
                for (final Food food : FOODS.subList(0, count)) {
                    mana += (int) (food.nutrition() * food.nutrition() * 70 * streak);
                    ticks += food.nutrition() * 10;
                }
                final double seconds = ticks / 20.0 / speed;
                final List<Flow> foods = new ArrayList<>(count);
                for (final Food food : FOODS.subList(0, count))
                    foods.add(Helpers.items("item:minecraft:" + food.id(), 1 / seconds));
                return model(
                    mana / seconds,
                    foods,
                    stat("Streak bonus", "×" + formatAmount(streak)),
                    stat("Feed", "one at a time, early food is lost"));
            });
    }

    private static PowerSource kekimurus() {
        return flower(
            "kekimurus",
            "Kekimurus",
            "Eats slices off cakes placed near it.",
            List.of(SOIL),
            read -> {
                final double speed = read.on(SOIL.id()) ? 2 : 1;
                // 1800 mana a slice every 80 ticks, seven slices a cake.
                return model(
                    1800 / 4.0 * speed,
                    List.of(Helpers.items("item:minecraft:cake", speed / 28)),
                    stat("Mana per cake", formatAmount(7 * 1800)));
            });
    }

    private static PowerSource munchdew() {
        return flower(
            "munchdew",
            "Munchdew",
            "Eats leaves, and rests 80 s whenever it runs out.",
            List.of(SOIL),
            read -> {
                final double speed = read.on(SOIL.id()) ? 2 : 1;
                // A leaf every fourth tick while there are any.
                return model(
                    160 * 5 * speed,
                    List.of(Helpers.items("item:minecraft:oak_leaves", 5 * speed)),
                    stat("Rest", "80 s if it runs out of leaves"));
            });
    }

    private static PowerSource entropinnyum() {
        return flower(
            "entropinnyum",
            "Entropinnyum",
            "Swallows the blast of TNT lit near it.",
            List.of(new PowerSetting.Number("every", "A TNT every", 4, 600, 1, 10, "s", null)),
            read -> {
                final double every = read.number("every");
                return model(
                    6500 / every,
                    List.of(Helpers.items("item:minecraft:tnt", 1 / every)),
                    stat("Takes a blast", "only while it holds no mana"));
            });
    }

    private static PowerSource flower(final String flower, final String name, final String blurb,
        final List<PowerSetting> settings, final Function<SettingsReader, PowerModel> compute) {
        return new PowerSource(PREFIX + flower, name, PowerGroup.BURNERS, null, blurb, settings, compute);
    }

    private static PowerModel model(final double manaPerSecond, final List<Flow> inputs, final Stat... stats) {
        return new PowerModel(
            0,
            inputs,
            List.of(new Flow(MANA, manaPerSecond, PowerModel.Unit.MANA)),
            List.of(stats));
    }

    private Botania() {}
}
