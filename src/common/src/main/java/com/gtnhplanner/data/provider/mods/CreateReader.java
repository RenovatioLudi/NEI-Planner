package com.gtnhplanner.data.provider.mods;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.common.collect.MapMaker;
import com.gtnhplanner.api.RecipePropertyAPI;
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

import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

/**
 * Create, Create Fabric and Create Fly. A machine's time and stress both come from its speed, which the card sets in
 * RPM. The formulas are the block entities' own tick code, so they count whole ticks.
 * <p>
 * The first two keep Create's classes ({@code getProcessingDuration}, {@code getRollableResults}); Create Fly's recipes
 * are records of its own ({@code time}, {@code results}), so each value is read under both names.
 */
public final class CreateReader extends ModReader {

    private static final String PREFIX = "create:", RPM = "create_rpm", STACK = "create_stack";

    /** A hand crank's speed. */
    private static final int DEFAULT_RPM = 32;

    /** A spout and an item drain take this long whatever they fill. */
    private static final int FILL_TICKS = 20;

    private static final Set<String> CATEGORIES = Set.of(
        "create:milling",
        "create:crushing",
        "create:pressing",
        "create:mixing",
        "create:automatic_shapeless",
        "create:automatic_brewing",
        "create:packing",
        "create:automatic_packing",
        "create:sawing",
        "create:block_cutting",
        "create:fan_washing",
        "create:fan_smoking",
        "create:fan_blasting",
        "create:fan_haunting",
        "create:sandpaper_polishing",
        "create:item_application",
        "create:deploying",
        "create:spout_filling",
        "create:draining",
        "create:mechanical_crafting",
        "create:automatic_shaped",
        "create:sequenced_assembly");

    /** The ticks a craft takes at a speed, for a batch of this many items. */
    private interface Timing {

        int ticks(int rpm, int batch);
    }

    /**
     * What the settings change: the stress impact of the machines, the slowest speed they work at, whether they take a
     * batch at once, and the time; no timing for a recipe whose time is typed on the card.
     */
    private record Plan(double impact, int minRpm, boolean batched, Timing timing) {}

    /** By the numbers' identity: two recipes with equal numbers may still differ at another speed. */
    private final Map<Numbers, Plan> plans = new MapMaker().weakKeys()
        .makeMap();

    @Override
    public boolean takes(final String uid) {
        return CATEGORIES.contains(uid);
    }

    @Override
    public void register() {
        machine("millstone", 1, 0);
        machine("crushing_wheels", 1, 1);
        machine("press", 1, 0);
        // A mixer needs medium speed.
        machine("mixer", 30, 0);
        machine("saw", 1, 1);
        // Up to 16 items in a stack take a fan no longer than one.
        machine("fan", 1, 16);
        machine("deployer", 1, 0);
        machine("crafter", 1, 0);
        machine("assembly", 1, 0);
        machine("spout", 0, 0);
        machine("item_drain", 0, 0);
        machine("hand", 0, 0);
    }

    /**
     * @param minRpm the slowest speed it works at, 0 for a machine without rotation
     * @param batch  the items it takes at once unless set otherwise, 0 for a machine that takes one
     */
    private static void machine(final String name, final int minRpm, final int batch) {
        final MachineProfile.Builder profile = profile(PREFIX + name, "Create", Energy.Unit.SU);
        if (minRpm > 0) profile
            .setting(SettingDef.intDef(RPM, DEFAULT_RPM, minRpm, 256, (v, c) -> v + "rpm"));
        if (batch > 0) profile
            .setting(SettingDef.intDef(STACK, batch, 1, 64, (v, c) -> v > 1 ? "≡" + v : null));
        MachineProfileRegistry.register(profile.build());
    }

    @Override
    public Numbers read(final Node node, final ModRecipeHandler<?> page, final int number) {
        final Object recipe = page.raw(number);
        final String uid = page.uid();
        switch (uid) {
            case "create:milling": {
                chances(node, recipe);
                final int duration = duration(recipe, 100);
                return numbers("millstone", impact("MILLSTONE", 4), (rpm, batch) -> milling(duration, rpm));
            }
            case "create:crushing": {
                chances(node, recipe);
                final int duration = duration(recipe, 100);
                // A pair of wheels.
                return batched(
                    "crushing_wheels",
                    2 * impact("CRUSHING_WHEEL", 8),
                    1,
                    (rpm, batch) -> crushing(duration, rpm, batch));
            }
            // A press takes as long over a basin as over a belt.
            case "create:pressing":
            case "create:packing":
            case "create:automatic_packing":
                chances(node, recipe);
                return numbers("press", impact("MECHANICAL_PRESS", 8), (rpm, batch) -> pressing(rpm));
            case "create:mixing":
            case "create:automatic_brewing":
            case "create:automatic_shapeless": {
                chances(node, recipe);
                // A shapeless crafting recipe has no time of its own, and the mixer takes it as 100.
                final int read = uid.equals("create:automatic_shapeless") ? 100 : duration(recipe, 100);
                final int duration = read > 0 ? read : 100;
                return numbers("mixer", impact("MECHANICAL_MIXER", 4), (rpm, batch) -> mixing(duration, rpm));
            }
            case "create:sawing": {
                chances(node, recipe);
                final int duration = duration(recipe, 50);
                return batched("saw", impact("MECHANICAL_SAW", 4), 1, (rpm, batch) -> sawing(duration, rpm, batch));
            }
            case "create:block_cutting":
                alternatives(node, recipe);
                return batched("saw", impact("MECHANICAL_SAW", 4), 1, (rpm, batch) -> sawing(50, rpm, batch));
            case "create:fan_washing":
            case "create:fan_haunting":
            case "create:fan_smoking":
            case "create:fan_blasting": {
                if (uid.equals("create:fan_washing") || uid.equals("create:fan_haunting")) chances(node, recipe);
                final int time = fanTime();
                return batched(
                    "fan",
                    impact("ENCASED_FAN", 2),
                    16,
                    (rpm, batch) -> time * ((batch - 1) / 16 + 1) + 1);
            }
            case "create:sandpaper_polishing":
                chances(node, recipe);
                // Sandpaper's use time.
                return numbers("hand", 0, (rpm, batch) -> 32);
            case "create:item_application":
                chances(node, recipe);
                held(node, recipe, false);
                return numbers("hand", 0, null);
            case "create:deploying":
                chances(node, recipe);
                held(node, recipe, true);
                return numbers("deployer", impact("DEPLOYER", 4), (rpm, batch) -> deploying(rpm));
            case "create:spout_filling":
                return numbers("spout", 0, (rpm, batch) -> FILL_TICKS);
            case "create:draining":
                return numbers("item_drain", 0, (rpm, batch) -> FILL_TICKS);
            case "create:sequenced_assembly":
                return assembly(node, recipe);
            default: {
                // Mechanical crafters: the time depends on how they are laid out, so the card asks for it. At least
                // one crafter for each filled cell, which the ports still are one each.
                int crafters = 0;
                for (final Port<?> port : node.inputs) if (port.getValue() instanceof ItemStack) crafters++;
                return numbers("crafter", crafters * impact("MECHANICAL_CRAFTER", 2), null);
            }
        }
    }

    @Override
    public EffectResult effect(final Numbers numbers, final Map<String, Object> settings) {
        final Plan plan = plans.get(numbers);
        if (plan == null) return super.effect(numbers, settings);
        final int rpm = Math.max(plan.minRpm(), MachineProfile.getInt(settings, RPM, DEFAULT_RPM));
        // Settings outlive a change of recipe, so only a machine that takes batches reads one.
        final int batch = plan.batched() ? Math.max(1, MachineProfile.getInt(settings, STACK, 1)) : 1;
        final int ticks = plan.timing() == null ? ticks(numbers, settings)
            : plan.timing()
                .ticks(rpm, batch);
        final double stress = plan.impact() * rpm;
        if (ticks <= 0) return new EffectResult(0, Math.round(stress), 1);
        return new EffectResult(0, 0, batch).exact(ticks, stress);
    }

    private Numbers numbers(final String machine, final double impact, final Timing timing) {
        return plan(machine, new Plan(impact, machine.equals("mixer") ? 30 : 1, false, timing), 1);
    }

    private Numbers batched(final String machine, final double impact, final int batch, final Timing timing) {
        return plan(machine, new Plan(impact, 1, true, timing), batch);
    }

    private Numbers plan(final String machine, final Plan plan, final int batch) {
        final int ticks = plan.timing() == null ? 0
            : plan.timing()
                .ticks(DEFAULT_RPM, batch);
        final Numbers numbers = new Numbers(
            PREFIX + machine,
            ticks,
            plan.impact() * DEFAULT_RPM,
            0,
            Energy.Unit.SU);
        plans.put(numbers, plan);
        return numbers;
    }

    // ---- the machines' times ----

    private static int milling(final int duration, final int rpm) {
        final int speed = clamp(rpm / 16, 1, 512);
        // One tick starts the recipe.
        return ceil(Math.max(1, duration), speed) + 1;
    }

    /**
     * A stack goes through the wheels as one, slower the more it holds, and is rolled once under 20 are left. The roll
     * clears the time, so the results drop on the next tick. One more tick takes the stack in.
     */
    private static int crushing(final int duration, final int rpm, final int batch) {
        final double speed = rpm / 50.0;
        final double first = batch > 1 ? clamp(4 * speed / (Math.log(batch) / Math.log(2)), 0.25, 20) : 20;
        return (int) Math.floor(Math.max(0, duration - 20) / first) + 3;
    }

    private static int pressing(final int rpm) {
        final int speed = (int) (1 + 59 * clamp(rpm / 512.0, 0, 1));
        // Down to 120, past 240, one tick to apply and one to finish.
        return ceil(120, speed) + 120 / speed + 2;
    }

    /** The mixer goes straight on to the next craft of the same recipe without rising. */
    private static int mixing(final int duration, final int rpm) {
        final int log = 31 - Integer.numberOfLeadingZeros(Math.max(1, (int) (512f / rpm)));
        int ticks = Math.max(1, log * (int) Math.ceil(duration / 100f * 15f) + 1);
        //#if <1.21.1
        // 1.20.1 ends a craft after 512 ticks at most.
        ticks = Math.min(512, ticks);
        //#endif
        return ticks + 1;
    }

    /** The saw cuts down to 5, then takes 20 more. */
    private static int sawing(final int duration, final int rpm, final int batch) {
        final double speed = clamp(rpm / 24.0, 1, 128);
        final int work = duration * Math.max(1, batch / 5);
        return (int) Math.floor(Math.max(0, work - 5) / speed) + 1 + (int) Math.ceil(20 / speed) + 1;
    }

    /** Out 1000, back 1000, rest 500, and one tick to change over after each. */
    private static int deploying(final int rpm) {
        final int speed = clamp(2 * rpm, 8, 512);
        return 2 * ceil(1000, speed) + ceil(500, speed) + 3;
    }

    private static int ceil(final int value, final int by) {
        return (value + by - 1) / by;
    }

    private static int clamp(final int value, final int min, final int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(final double value, final double min, final double max) {
        return Math.max(min, Math.min(max, value));
    }

    // ---- ports ----

    private static int duration(final Object recipe, final int missing) {
        return (int) Reflect.number(recipe, "getProcessingDuration", Reflect.number(recipe, "time", missing));
    }

    private static double chance(final Object output) {
        return Reflect.number(output, "getChance", Reflect.number(output, "chance", 1));
    }

    /** A processing output's item. */
    private static ItemStack stack(final Object output) {
        Object made = Reflect.get(output, "getStack");
        if (made == null) made = Reflect.get(output, "create");
        return made instanceof final net.minecraft.world.item.ItemStack stack ? ItemStack.of(stack) : null;
    }

    private static List<?> list(final Object value) {
        return value instanceof final List<?> list ? list : List.of();
    }

    /** The item outputs are the recipe's results, in its order. */
    private static void chances(final Node node, final Object recipe) {
        Object results = Reflect.get(recipe, "getRollableResults");
        if (results == null) results = Reflect.get(recipe, "results");
        final List<Object> made = new ArrayList<>();
        for (final Object output : list(results)) if (stack(output) != null) made.add(output);
        int at = 0;
        for (final Port<?> port : node.outputs) {
            if (!(port.getValue() instanceof ItemStack) || at >= made.size()) continue;
            port.setChance((float) chance(made.get(at++)));
        }
    }

    /** Deploying and applying by hand: the held item is JEI's second input, and Create Fly's first. */
    private static void held(final Node node, final Object recipe, final boolean deployer) {
        final boolean fly = Reflect.get(recipe, "keepHeldItem") instanceof Boolean;
        final int at = fly ? 0 : 1;
        if (at < node.inputs.size())
            use(node.inputs, at, keeps(recipe) && !(deployer && sandpaper(node.inputs.get(at))));
    }

    /**
     * A deployer holding sandpaper polishes, which wears it. Create Fly's JEI marks these recipes as keeping it.
     */
    private static boolean sandpaper(final Port<?> port) {
        final Class<?> paper = find("content.equipment.sandPaper.SandPaperItem");
        return paper != null && port.getValue() instanceof final ItemStack stack && paper.isInstance(stack.vanilla()
            .getItem());
    }

    private static boolean keeps(final Object recipe) {
        return Boolean.TRUE.equals(Reflect.get(recipe, "shouldKeepHeldItem"))
            || Boolean.TRUE.equals(Reflect.get(recipe, "keepHeldItem"));
    }

    /**
     * A held item the recipe keeps is not an input; one with durability (sandpaper) loses a point a craft; any other
     * is used up.
     */
    private static void use(final List<Port<?>> inputs, final int at, final boolean kept) {
        final Port<?> port = inputs.get(at);
        if (!(port.getValue() instanceof final ItemStack stack)) return;
        if (kept) {
            inputs.remove(at);
            return;
        }
        final int uses = stack.vanilla()
            .getMaxDamage();
        if (uses > 0) port.setChance(port.getChance() / uses);
    }

    /**
     * A stonecutter recipe on the saw: without a filter the saw makes each of the item's results in turn, so each comes
     * out once in as many crafts as there are.
     */
    private static void alternatives(final Node node, final Object recipe) {
        Object outputs = Reflect.get(recipe, "getOutputs");
        if (outputs == null) outputs = Reflect.get(recipe, "outputs");
        final List<ItemStack> made = new ArrayList<>();
        collect(outputs, made);
        if (made.isEmpty()) return;
        node.outputs.removeIf(p -> p.getValue() instanceof ItemStack);
        for (final ItemStack stack : made)
            node.outputs.add(new Port<>(RecipePropertyAPI.ITEM, stack, 1f / made.size()));
    }

    /** Stacks, or lists of them; Create Fly lists templates that make the stack. */
    private static void collect(final Object value, final List<ItemStack> into) {
        if (value instanceof final List<?> list) {
            for (final Object each : list) collect(each, into);
            return;
        }
        final Object made = value instanceof net.minecraft.world.item.ItemStack ? value : Reflect.get(value, "create");
        if (made instanceof final net.minecraft.world.item.ItemStack stack) {
            final ItemStack out = ItemStack.of(stack);
            if (out != null) into.add(out);
        }
    }

    /**
     * A sequenced assembly: one card for the whole line, its steps one after another. JEI lists one loop's inputs and
     * none of the failed results.
     */
    private Numbers assembly(final Node node, final Object recipe) {
        final int loops = Math
            .max(1, (int) Reflect.number(recipe, "getLoops", Reflect.number(recipe, "loops", 1)));
        final List<Object> steps = new ArrayList<>();
        final Object sequence = Reflect.get(recipe, "getSequence");
        if (sequence != null) {
            for (final Object step : list(sequence)) steps.add(Reflect.get(step, "getRecipe"));
        } else {
            // Create Fly lists every loop's steps.
            final List<?> all = list(Reflect.get(recipe, "sequence"));
            steps.addAll(all.subList(0, all.size() / loops));
        }

        // The first input is what goes round the loops; the others are taken on every one.
        for (int i = 1; i < node.inputs.size(); i++) {
            final Object value = node.inputs.get(i)
                .getValue();
            if (value instanceof final ItemStack stack) stack.stackSize *= loops;
            else if (value instanceof final FluidStack fluid) fluid.amount *= loops;
        }

        int deploys = 0, presses = 0, fills = 0, from = 1;
        boolean known = !steps.isEmpty();
        final List<Integer> cuts = new ArrayList<>();
        for (final Object step : steps) {
            switch (step == null ? "" : step.getClass()
                .getSimpleName()) {
                case "DeployerApplicationRecipe" -> {
                    deploys++;
                    Object held = Reflect.get(step, "getRequiredHeldItem");
                    if (held == null) held = Reflect.get(step, "ingredient");
                    final int at = find(node.inputs, from, held);
                    if (at < 0) continue;
                    final int before = node.inputs.size();
                    use(node.inputs, at, keeps(step) && !sandpaper(node.inputs.get(at)));
                    from = node.inputs.size() < before ? at : at + 1;
                }
                case "PressingRecipe" -> presses++;
                case "FillingRecipe" -> fills++;
                case "CuttingRecipe" -> cuts.add(duration(step, 50));
                default -> known = false;
            }
        }
        assemblyResults(node, recipe);

        // Each step is a machine of its own, and all of them turn all the time.
        final double impact = deploys * impact("DEPLOYER", 4) + presses * impact("MECHANICAL_PRESS", 8)
            + cuts.size() * impact("MECHANICAL_SAW", 4);
        final int deployed = deploys, pressed = presses, filled = fills;
        final Timing timing = !known ? null : (rpm, batch) -> {
            int loop = deployed * deploying(rpm) + pressed * pressing(rpm) + filled * FILL_TICKS;
            for (final int cut : cuts) loop += sawing(cut, rpm, 1);
            return loops * loop;
        };
        return numbers("assembly", impact, timing);
    }

    /** The first item input from {@code from} on that the ingredient takes; -1 for none. */
    private static int find(final List<Port<?>> inputs, final int from, final Object ingredient) {
        if (!(ingredient instanceof final Ingredient wanted)) return -1;
        for (int i = from; i < inputs.size(); i++) if (inputs.get(i)
            .getValue() instanceof final ItemStack stack && wanted.test(stack.vanilla())) return i;
        return -1;
    }

    /** The result's chance, and the items a failed assembly leaves instead, by their weights. */
    private static void assemblyResults(final Node node, final Object recipe) {
        final List<?> pool = list(Reflect.get(recipe, "resultPool"));
        final List<?> failed;
        final double chance, share;
        if (!pool.isEmpty()) {
            // The result is the first of one weighted pool.
            final double total = weight(pool);
            if (total <= 0) return;
            chance = chance(pool.get(0)) / total;
            failed = pool.subList(1, pool.size());
            share = 1 / total;
        } else {
            final Object result = Reflect.get(recipe, "result");
            if (result == null) return;
            chance = chance(result);
            failed = list(Reflect.get(recipe, "junks"));
            final double total = weight(failed);
            share = total > 0 ? (1 - chance) / total : 0;
        }
        for (final Port<?> port : node.outputs) if (port.getValue() instanceof ItemStack) {
            port.setChance((float) chance);
            break;
        }
        for (final Object output : failed) {
            final ItemStack stack = stack(output);
            final float left = (float) (chance(output) * share);
            if (stack != null && left > 0) node.outputs.add(new Port<>(RecipePropertyAPI.ITEM, stack, left));
        }
    }

    private static double weight(final List<?> outputs) {
        double total = 0;
        for (final Object output : outputs) total += chance(output);
        return total;
    }

    // ---- the server's settings ----

    /** A machine block's stress impact as the server has it, else Create's default. */
    private static double impact(final String block, final double missing) {
        try {
            final Class<?> blocks = find("AllBlocks"), values = find("api.stress.BlockStressValues");
            if (blocks == null || values == null) return missing;
            final Object entry = blocks.getField(block)
                .get(null);
            // Create registers through entries; Create Fly holds the blocks themselves.
            final Object held = entry instanceof Block ? entry : Reflect.get(entry, "get");
            if (!(held instanceof final Block found)) return missing;
            final Object impact = values.getMethod("getImpact", Block.class)
                .invoke(null, found);
            return impact instanceof final Number n ? n.doubleValue() : missing;
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            return missing;
        }
    }

    /** The ticks a fan takes for up to 16 items. */
    private static int fanTime() {
        try {
            final Class<?> configs = find("infrastructure.config.AllConfigs");
            if (configs == null) return 150;
            final Object server = configs.getMethod("server")
                .invoke(null);
            final Object value = Reflect.get(Reflect.get(server, "kinetics"), "fanProcessingTime");
            return (int) Reflect.number(value, "get", 150);
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            return 150;
        }
    }

    /** A class of Create's, or of Create Fly's. */
    private static Class<?> find(final String name) {
        for (final String root : new String[] { "com.simibubi.create.", "com.zurrtum.create." }) {
            try {
                return Class.forName(root + name, false, CreateReader.class.getClassLoader());
            } catch (final ClassNotFoundException | LinkageError e) {
                // The other one, or none.
            }
        }
        return null;
    }
}
