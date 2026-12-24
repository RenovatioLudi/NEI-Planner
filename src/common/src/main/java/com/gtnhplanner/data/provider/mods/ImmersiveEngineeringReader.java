package com.gtnhplanner.data.provider.mods;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.gtnhplanner.compat.jei.ModRecipeHandler;
import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.Item;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.data.MachineProfile;
import com.gtnhplanner.data.MachineProfileRegistry;
import com.gtnhplanner.data.SettingDef;
import com.gtnhplanner.data.effect.EffectResult;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.flowchart.Port;
import com.gtnhplanner.power.Energy;

/**
 * Immersive Engineering's machine pages. A card is one machine that is always fed: it runs as many crafts at once as
 * the machine holds. The two pages that only list a fuel or a fertilizer are left to the generic handler. Furnace fuel,
 * arc electrodes, sawblades and the cloche's fertilizer item are not on the pages' numbers and are not counted.
 */
public final class ImmersiveEngineeringReader extends ModReader {

    private static final String NAMESPACE = "immersiveengineering:";

    private static final Set<String> CATEGORIES = Set.of(
        "coke_oven",
        "alloy",
        "blast_furnace",
        "cloche",
        "metal_press",
        "crusher",
        "sawmill",
        "blueprint",
        "squeezer",
        "fermenter",
        "refinery",
        "arc_furnace",
        "arc_recycling",
        "bottling_machine",
        "bottling_potions",
        "bottling_buckets",
        "mixer",
        "mixer_potions");

    private static final String PLAIN = "ie:plain", BLAST = "ie:blast", CLOCHE = "ie:cloche",
        CONVEYOR = "ie:conveyor", WORKBENCH = "ie:workbench", CRUSHER = "ie:crusher", SAWMILL = "ie:sawmill",
        VAT = "ie:vat", ARC = "ie:arc", MIXER_1 = "ie:mixer1", MIXER_2 = "ie:mixer2", MIXER_4 = "ie:mixer4",
        MIXER_8 = "ie:mixer8";

    private static final String PREHEATERS = "ie_preheaters", FERTILIZER = "ie_fertilizer",
        OVERDRIVE = "ie_overdrive", PARALLEL = "ie_parallel";

    /** Set as a blast card is read: whether its machine is the crude furnace, which takes no preheaters. */
    private static final String CRUDE = "ie_crude_furnace";

    /** The crafts a machine holds at once: the sawmill's line, squeezer and fermenter, arc furnace, mixer. */
    private static final Map<String, Integer> PARALLELS = Map
        .of(SAWMILL, 6, VAT, 8, ARC, 12, MIXER_8, 8, MIXER_4, 4, MIXER_2, 2);

    /** Ticks of work a tick at most when the machine gets more power than it draws. */
    private static final Map<String, Integer> OVERDRIVES = Map
        .of(CRUSHER, 5, MIXER_8, 8, MIXER_4, 8, MIXER_2, 8, MIXER_1, 8);

    @Override
    public boolean takes(final String uid) {
        return uid.startsWith(NAMESPACE) && CATEGORIES.contains(uid.substring(NAMESPACE.length()));
    }

    @Override
    public void register() {
        for (final String id : List.of(PLAIN, CONVEYOR, WORKBENCH)) MachineProfileRegistry.register(machine(id).build());
        MachineProfileRegistry.register(
            machine(BLAST)
                .setting(
                    SettingDef.intDef(PREHEATERS, 0, 0, 2, (v, c) -> v > 0 ? "PH" + v : null)
                        .withVisibility((ctx, s) -> MachineProfile.getInt(s, CRUDE, 0) == 0))
                .build());
        MachineProfileRegistry.register(
            machine(CLOCHE)
                .setting(SettingDef.intDef(FERTILIZER, 100, 100, 1000, (v, c) -> v > 100 ? "F" + v + "%" : null))
                .build());
        for (final String id : List.of(CRUSHER, SAWMILL, VAT, ARC, MIXER_1, MIXER_2, MIXER_4, MIXER_8)) {
            final MachineProfile.Builder builder = machine(id);
            final Integer parallels = PARALLELS.get(id);
            if (parallels != null) builder.setting(
                SettingDef.intDef(PARALLEL, parallels, 1, parallels, (v, c) -> v > 1 ? "∥" + v : null));
            final Integer overdrive = OVERDRIVES.get(id);
            if (overdrive != null) builder.setting(
                SettingDef.intDef(OVERDRIVE, 1, 1, overdrive, (v, c) -> v > 1 ? "OD" + v : null));
            MachineProfileRegistry.register(builder.build());
        }
    }

    private static MachineProfile.Builder machine(final String id) {
        return profile(id, "Immersive Engineering", Energy.Unit.FE);
    }

    /**
     * A new card takes the first machine: the Auto Workbench, whose times a blueprint card has, and the Improved Blast
     * Furnace, which takes preheaters.
     */
    @Override
    public int rank(final String uid, final ItemStack catalyst) {
        final String name = String.valueOf(Item.itemRegistry.getNameForObject(catalyst.getItem()));
        return name.equals("immersiveengineering:workbench") || name.equals("immersiveengineering:blast_furnace") ? 1
            : 0;
    }

    @Override
    public Numbers read(final Node node, final ModRecipeHandler<?> page, final int number) {
        final Object recipe = page.raw(number);
        final String category = page.uid()
            .substring(NAMESPACE.length());
        switch (category) {
            case "coke_oven", "alloy" -> {
                //#if >=1.21.1
                if (category.equals("coke_oven")) batch(node.outputs, recipe);
                //#endif
                return numbers(PLAIN, (int) Reflect.number(recipe, "time", 0), 0);
            }
            case "blast_furnace" -> {
                node.machineConfig.settings.put(
                    CRUDE,
                    node.machineName != null && node.machineName.startsWith("item:immersiveengineering:blast_furnace:")
                        ? 1
                        : 0);
                // The furnace draws nothing: this is what each preheater does.
                return numbers(
                    BLAST,
                    (int) Reflect.number(recipe, "time", 0),
                    config("preheater_consumption", 32));
            }
            case "cloche" -> {
                return cloche(node, recipe);
            }
            default -> {}
        }

        // The mod's getters have the server's time and energy settings in them.
        final int time = (int) Reflect.number(recipe, "getTotalProcessTime", 0);
        final int total = (int) Reflect.number(recipe, "getTotalProcessEnergy", 0);
        // The machine draws a whole number a tick.
        final int draw = time > 0 ? total / time : 0;
        String profile = PLAIN;
        switch (category) {
            case "metal_press" -> {
                profile = CONVEYOR;
                // Before 1.21 the mold is an input slot.
                if (Reflect.get(recipe, "mold") instanceof final net.minecraft.world.item.Item mold)
                    dropExtra(node.inputs, 1, stack -> stack.vanilla()
                        .getItem() == mold, false);
            }
            case "blueprint" -> {
                profile = WORKBENCH;
                // Before 1.21 the blueprint is an input slot, the first one.
                final int taken = size(Reflect.get(recipe, "inputs"));
                if (taken > 0) dropExtra(
                    node.inputs,
                    taken,
                    stack -> "immersiveengineering:blueprint"
                        .equals(Item.itemRegistry.getNameForObject(stack.getItem())),
                    true);
            }
            // The only item a refinery page shows is its catalyst.
            case "refinery" -> node.inputs.removeIf(port -> port.getValue() instanceof ItemStack);
            case "crusher" -> {
                profile = CRUSHER;
                final List<Chanced> secondary = chanced(Reflect.get(recipe, "secondaryOutputs"));
                secondary.removeIf(c -> c.chance() <= 0);
                setChances(node.outputs, secondary);
            }
            case "arc_furnace", "arc_recycling" -> {
                profile = ARC;
                final List<Chanced> last = chanced(Reflect.get(recipe, "secondaryOutputs"));
                final net.minecraft.world.item.ItemStack slag = vanilla(Reflect.get(recipe, "slag"));
                if (!slag.isEmpty()) last.add(new Chanced(slag, 1f));
                setChances(node.outputs, last);
            }
            case "sawmill" -> {
                profile = SAWMILL;
                dropStripped(node.outputs, recipe);
            }
            case "squeezer", "fermenter" -> profile = VAT;
            case "bottling_machine", "bottling_potions", "bottling_buckets" -> profile = CONVEYOR;
            case "mixer", "mixer_potions" -> {
                // Each craft holds its own input slots, out of 8.
                final int at = 8 / Math.max(1, size(Reflect.get(recipe, "itemInputs")));
                profile = at >= 8 ? MIXER_8 : at >= 4 ? MIXER_4 : at >= 2 ? MIXER_2 : MIXER_1;
            }
            default -> {}
        }
        return numbers(profile, time, draw);
    }

    @Override
    public EffectResult effect(final Numbers numbers, final Map<String, Object> settings) {
        final int ticks = ticks(numbers, settings);
        if (ticks <= 0) return super.effect(numbers, settings);
        final double draw = numbers.energy();
        final String profile = numbers.profile();
        switch (profile) {
            case CONVEYOR -> {
                // The next item starts once this one is past the belt and the press or the lift: throughput beats the
                // recipe's time, and the crafts that overlap all draw.
                final double interval = Math.ceil(ticks >= 60 ? ticks - 23.75 : ticks * 29 / 48.0);
                return new EffectResult(0, 0, 1).exact(interval, draw * ticks / interval);
            }
            case WORKBENCH -> {
                // The auto workbench only queues a craft every 16 ticks, once the one before is 0.4375 done.
                final double interval = Math.ceil(ticks * 0.4375 / 16) * 16;
                return new EffectResult(0, 0, 1).exact(interval, draw * ticks / interval);
            }
            case BLAST -> {
                final int preheaters = MachineProfile.getInt(settings, CRUDE, 0) > 0 ? 0
                    : clamp(MachineProfile.getInt(settings, PREHEATERS, 0), 0, 2);
                final double time = Math.ceil(ticks / (1.0 + preheaters));
                return new EffectResult(0, 0, 1).exact(time, preheaters * draw);
            }
            case CLOCHE -> {
                final double fertilizer = clamp(MachineProfile.getInt(settings, FERTILIZER, 100), 100, 1000) / 100.0;
                // One tick of each craft is the harvest, which fertilizer does not shorten.
                final double time = Math.ceil((ticks - 1) / fertilizer - 1e-6) + 1;
                // The fluid is used up by the tick, so a faster craft takes less of it.
                return new EffectResult(0, 0, 1).exact(time, draw)
                    .multipliers(new double[] { time / ticks }, null);
            }
            default -> {
                final int most = PARALLELS.getOrDefault(profile, 1);
                final int parallel = clamp(MachineProfile.getInt(settings, PARALLEL, most), 1, most);
                final int overdrive = clamp(
                    MachineProfile.getInt(settings, OVERDRIVE, 1),
                    1,
                    OVERDRIVES.getOrDefault(profile, 1));
                final double time = Math.ceil(ticks / (double) overdrive);
                // Every craft in the machine draws its own power.
                return new EffectResult(0, 0, parallel).exact(time, draw * ticks / time * parallel);
            }
        }
    }

    //#if >=1.21.1
    /** The coke oven takes up to the recipe's input count at once and makes that many of each output. */
    private static void batch(final List<Port<?>> outputs, final Object recipe) {
        int crafts = (int) Reflect.number(Reflect.get(recipe, "input"), "getCount", 1);
        // A batch has to fit the output slot and the creosote tank.
        final net.minecraft.world.item.ItemStack output = vanilla(Reflect.get(recipe, "output"));
        if (!output.isEmpty()) crafts = Math.min(crafts, 64 / output.getCount());
        final int creosote = (int) Reflect.number(recipe, "creosoteOutput", 0);
        if (creosote > 0) crafts = Math.min(crafts, 12000 / creosote);
        if (crafts <= 1) return;
        for (final Port<?> port : outputs) {
            if (port.getValue() instanceof final ItemStack stack) stack.stackSize *= crafts;
            else if (port.getValue() instanceof final FluidStack fluid) fluid.amount *= crafts;
        }
    }
    //#endif

    /**
     * The garden cloche: the recipe's time is growth, not ticks. Seed and soil stay, and the fluid (water before 1.21)
     * goes in doses that each last a number of growing ticks.
     */
    private static Numbers cloche(final Node node, final Object recipe) {
        node.inputs.removeIf(port -> port.getValue() instanceof ItemStack);
        final int growth = (int) Reflect.number(recipe, "time", 0);
        final double speed = config("cloche_growth_mod", 1);
        final int ticks = growth > 0 && speed > 0 ? (int) Math.ceil(growth / speed - 1e-6) + 1 : 0;
        final double dose = config("cloche_fertilizer", 6000);
        final double fluid = dose > 0 ? config("cloche_fluid", 250) * ticks / dose : 0;
        if (fluid > 0) for (final Port<?> port : node.inputs) {
            if (!(port.getValue() instanceof final FluidStack stack)) continue;
            stack.amount = (int) Math.max(1, Math.round(fluid));
            port.setExactAmount(fluid);
        }
        setChances(node.outputs, chanced(Reflect.get(recipe, "outputs")));
        return numbers(CLOCHE, ticks, config("cloche_consumption", 8));
    }

    private static Numbers numbers(final String profile, final int ticks, final double draw) {
        return new Numbers(profile, ticks, draw, 0, Energy.Unit.FE);
    }

    /** A number of the server's machine settings. */
    private static double config(final String name, final double missing) {
        try {
            final Object machines = Class.forName("blusunrize.immersiveengineering.common.config.IEServerConfig")
                .getField("MACHINES")
                .get(null);
            return Reflect.get(Reflect.get(machines, name), "get") instanceof final Number n ? n.doubleValue()
                : missing;
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            return missing;
        }
    }

    /** An output of the recipe and how often it comes. */
    private record Chanced(net.minecraft.world.item.ItemStack stack, float chance) {}

    /** The outputs of a list that are not empty; those without a chance of their own always come. */
    private static List<Chanced> chanced(final Object list) {
        final List<Chanced> out = new ArrayList<>();
        if (!(list instanceof final Iterable<?> entries)) return out;
        for (final Object entry : entries) {
            final Object held = Reflect.get(entry, "stack");
            final net.minecraft.world.item.ItemStack stack = vanilla(held != null ? held : entry);
            if (!stack.isEmpty()) out.add(new Chanced(stack, (float) Reflect.number(entry, "chance", 1)));
        }
        return out;
    }

    /** The stack in one of the mod's lazy or tag outputs; empty when there is none. */
    private static net.minecraft.world.item.ItemStack vanilla(final Object output) {
        final Object held = output instanceof net.minecraft.world.item.ItemStack ? output
            : output instanceof final Supplier<?> supplier ? supplier.get() : Reflect.get(output, "get");
        return held instanceof final net.minecraft.world.item.ItemStack stack ? stack
            : net.minecraft.world.item.ItemStack.EMPTY;
    }

    /** The page lists {@code last} after its other item outputs: gives those ports their chances. */
    private static void setChances(final List<Port<?>> ports, final List<Chanced> last) {
        final List<Port<?>> items = items(ports);
        final int from = items.size() - last.size();
        if (from < 0) return;
        for (int i = 0; i < last.size(); i++) if (!(items.get(from + i)
            .getValue() instanceof final ItemStack stack) || stack.vanilla()
                .getItem() != last.get(i)
                    .stack()
                    .getItem())
            return;
        for (int i = 0; i < last.size(); i++) items.get(from + i)
            .setChance(
                last.get(i)
                    .chance());
    }

    /** With a sawblade in, the stripped log is only a step on the way to the planks; the page lists it first. */
    private static void dropStripped(final List<Port<?>> outputs, final Object recipe) {
        final net.minecraft.world.item.ItemStack stripped = vanilla(Reflect.get(recipe, "stripped"));
        if (stripped.isEmpty() || vanilla(Reflect.get(recipe, "output")).isEmpty()) return;
        for (final Port<?> port : items(outputs)) {
            if (port.getValue() instanceof final ItemStack stack && stack.vanilla()
                .getItem() == stripped.getItem()) outputs.remove(port);
            return;
        }
    }

    /**
     * Drops one item input that matches, the first or the last, when the page shows more items than the recipe takes.
     */
    private static void dropExtra(final List<Port<?>> inputs, final int taken, final Predicate<ItemStack> extra,
        final boolean first) {
        final List<Port<?>> items = items(inputs);
        if (items.size() <= taken) return;
        for (int i = 0; i < items.size(); i++) {
            final Port<?> port = items.get(first ? i : items.size() - 1 - i);
            if (port.getValue() instanceof final ItemStack stack && extra.test(stack)) {
                inputs.remove(port);
                return;
            }
        }
    }

    private static List<Port<?>> items(final List<Port<?>> ports) {
        final List<Port<?>> items = new ArrayList<>();
        for (final Port<?> port : ports) if (port.getValue() instanceof ItemStack) items.add(port);
        return items;
    }

    /** The mod's lists are arrays before 1.21. */
    private static int size(final Object list) {
        if (list instanceof final Object[] array) return array.length;
        return list instanceof final List<?> entries ? entries.size() : 0;
    }

    private static int clamp(final int value, final int min, final int max) {
        return Math.max(min, Math.min(max, value));
    }
}
