package com.gtnhplanner.ui.card;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.gtnhplanner.compat.mc.Item;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.FluidStack;

import com.gtnhplanner.api.RecipePropertyAPI;
import com.gtnhplanner.data.MachineConfig;
import com.gtnhplanner.data.effect.EffectResult;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.flowchart.Port;
import com.gtnhplanner.data.flowchart.balancer.Balancer;
import com.gtnhplanner.power.Energy;
import com.gtnhplanner.power.PowerModel;
import com.gtnhplanner.power.PowerRegistry;
import com.gtnhplanner.power.PowerSource;
import com.gtnhplanner.power.game.PowerPorts;

import com.gtnhplanner.compat.nei.PositionedStack;
import com.gtnhplanner.compat.nei.IRecipeHandler;
import com.gtnhplanner.compat.nei.RecipeCatalysts;
import com.gtnhplanner.compat.nei.RecipeHandlerRef;

/**
 * Everything a recipe card shows, read once from the node, its effect after settings and overclocking, and the
 * solve result. Built on the client thread whenever the plan changes; never per frame.
 */
public final class CardModel {

    public static final String GT_PROFILE = "gregtech:unified";
    /** Below this (per second) an extra flow is solver dust, not a row. */
    static final double EXTRA_EPS = 1e-6;

    /**
     * One port as drawn; {@code wired} when a wire or drawer is on it (or it needs none: nothing is used up).
     * {@code extra} is the part of {@code perSecond} the solve sends out of the plan (an output) or brings into it (an
     * input) at this port with no drawer there: the card shows it as a row of its own under the port.
     */
    public record PortView(int index, boolean output, ItemStack item, FluidStack fluid, String name, float chance,
        double perSecond, boolean wired, String key, double extra) {

        /** What the port's wires carry: its rate less the extra. */
        public double wiredPerSecond() {
            return Math.max(0, perSecond - extra);
        }

        public boolean hasExtra() {
            return extra > EXTRA_EPS;
        }

        public boolean isFluid() {
            return fluid != null;
        }

        /** Energy (a generator's output, a craft's mana): drawn as a bolt. */
        public boolean isPower() {
            return com.gtnhplanner.ui.Resources.isPower(key);
        }

        /** The stack NEI should see for R/U and tooltips. */
        public ItemStack lookupStack() {
            return item;
        }
    }

    public final Node node;
    public final String machineName;
    /** Machines that run this recipe, from NEI's catalysts; the first is the default picture. */
    public final List<ItemStack> catalysts;
    public final ItemStack machineStack;
    public final boolean gregtech;
    public final String tier;
    public final int amps;
    public final boolean multiblock;
    public final int coilHeat;
    public final boolean usesHeat;
    public final int parallels;
    public final List<PortView> inputs;
    public final List<PortView> outputs;
    public final int durationTicks;
    /** The recipe has no time of its own (crafting by hand, spirit fire): a count of machines says nothing. */
    public boolean instant;
    public final long euPerTick;
    public final double machines;
    public final boolean pinned;
    public final ItemStack circuit;
    /** The recipe's minimum coil heat (K), 0 when it needs none. */
    public final int recipeHeat;
    /** A non-recipe machine's source, model and readings; null on a recipe card. */
    public final PowerView power;
    /**
     * The website's machine maths for a GregTech card (machines/web): the run, its parallels and why it would not
     * start; null on any other card, and on the Tree Growth Simulator and Bacterial Vat (their own models).
     */
    public final com.gtnhplanner.machines.web.NodeMath.Result web;
    /** Steam one machine burns, L/t (the website's getNodeSteamReport); 0 on anything but a steam machine. */
    public final double steamPerTick;
    private final boolean steam;

    /**
     * A power card's source and its model at the card's settings, with the stat lines to show: the model's own, then
     * the flows that could not be ports. {@code source} is null when the plan names a source this build does not know.
     */
    public record PowerView(PowerSource source, PowerModel model, List<PowerModel.Stat> stats) {

        /** EU/t one machine makes; 0 for a parasitic one. */
        public double madePerMachine() {
            return model == null ? 0 : Math.max(0, model.euPerTick());
        }
    }

    private CardModel(final Node node, final String machineName, final List<ItemStack> catalysts,
        final ItemStack machineStack, final boolean gregtech, final String tier, final int amps,
        final boolean multiblock, final int coilHeat, final boolean usesHeat, final int parallels,
        final List<PortView> inputs, final List<PortView> outputs, final int durationTicks, final long euPerTick,
        final double machines, final boolean pinned, final ItemStack circuit, final int recipeHeat,
        final PowerView power, final com.gtnhplanner.machines.web.NodeMath.Result web, final double steamPerTick,
        final boolean steam) {
        this.node = node;
        this.machineName = machineName;
        this.catalysts = catalysts;
        this.machineStack = machineStack;
        this.gregtech = gregtech;
        this.tier = tier;
        this.amps = amps;
        this.multiblock = multiblock;
        this.coilHeat = coilHeat;
        this.usesHeat = usesHeat;
        this.parallels = parallels;
        this.inputs = inputs;
        this.outputs = outputs;
        this.durationTicks = durationTicks;
        this.euPerTick = euPerTick;
        this.machines = machines;
        this.pinned = pinned;
        this.circuit = circuit;
        this.recipeHeat = recipeHeat;
        this.power = power;
        this.web = web;
        this.steamPerTick = steamPerTick;
        this.steam = steam;
    }

    public boolean isPower() {
        return power != null;
    }

    /** A GregTech card on a steam machine: no voltage, so no tier ({@link #tier} is ""). */
    public boolean steam() {
        return steam;
    }

    private static boolean steam(final ItemStack machine) {
        final com.gtnhplanner.ui.gt.GtMachines.Kind kind = com.gtnhplanner.ui.gt.GtMachines.of(machine);
        return kind != null && kind.steam();
    }

    /** What one steam machine burns, L/t, by the website's steam bill; 0 when its maths do not cover the card. */
    private static double steamPerTick(final Node node, final MachineConfig cfg) {
        final com.gtnhplanner.machines.web.Web.Recipe recipe = com.gtnhplanner.machines.game.WebEffect.recipe(node);
        if (recipe == null) return 0;
        final com.gtnhplanner.machines.web.PowerReport.Steam s = com.gtnhplanner.machines.web.PowerReport
            .steam(recipe, com.gtnhplanner.machines.game.WebCards.node(node, cfg, recipe));
        return s == null ? 0 : s.drawSteamPerTick();
    }

    /**
     * What one card's recipes (one, or a shared machine's several) ask of the machine's structure, for its ghost in the
     * world: the coil when a recipe needs heat, and the most fluid outputs and item inputs of any of them.
     */
    public static com.gtnhplanner.ui.gt.StructureGhosts.Needs structureNeeds(final List<CardModel> models) {
        int coil = 0, fluids = 0, items = 0;
        for (final CardModel m : models) {
            if (m == null) continue;
            if (m.usesHeat) coil = Math.max(coil, m.coilHeat);
            int f = 0, i = 0;
            for (final PortView p : m.outputs) if (p.isFluid()) f++;
            for (final PortView p : m.inputs) if (!p.isFluid() && !p.isPower() && p.item() != null) i++;
            fluids = Math.max(fluids, f);
            items = Math.max(items, i);
        }
        return new com.gtnhplanner.ui.gt.StructureGhosts.Needs(coil, fluids, items);
    }

    /**
     * Energy a tick the solved machines make (average), in the card's unit: a generator's output, or what a mod's recipe
     * puts out of its energy ports; 0 on any other card.
     */
    public double madeEuPerTick() {
        if (power != null) return power.madePerMachine() * machines;
        double made = 0;
        for (final PortView p : outputs)
            if (com.gtnhplanner.ui.Resources.isDraw(p.key()) && unit().key.equals(p.key())) made += p.perSecond() / 20;
        return made;
    }

    /**
     * Mana, source or flux a second the solved machines take, or put out ({@code output}), in the card's unit: these
     * have no draw a tick. 0 on a card of any other unit.
     */
    public double amountPerSecond(final boolean output) {
        if (!unit().amount()) return 0;
        double sum = 0;
        for (final PortView p : output ? outputs : inputs) if (unit().key.equals(p.key())) sum += p.perSecond();
        return sum;
    }

    /** Average EU/t for the solved count (the board's power key may show it as amps). */
    public double powerEuPerTick() {
        return euPerTick * machines;
    }

    /**
     * The unit the card's power is in: a recipe card's machine profile says it (HE on NTM's), a generator's is its
     * source's, a custom rate's the energy it holds.
     */
    public Energy.Unit unit() {
        if (!isPower()) return node.machineConfig.getProfile()
            .energyUnit();
        if (com.gtnhplanner.power.sources.Ntm.is(node.powerSource)) return Energy.Unit.HE;
        if (com.gtnhplanner.power.sources.Botania.is(node.powerSource)) return Energy.Unit.MANA;
        final Energy.Unit held = com.gtnhplanner.power.CustomRate.is(node)
            ? Energy.Unit.of(com.gtnhplanner.power.CustomRate.resource(node))
            : null;
        return held != null ? held : Energy.Unit.EU;
    }

    /** The unit the card's power is read in. */
    public String energyUnit() {
        return com.gtnhplanner.ui.theme.Fmt.powerUnit(unit()).trim();
    }

    /**
     * A GregTech recipe the game would not start: the website's power report says why (too few amps, hatches more
     * than a tier below the recipe, a structural gate). Without it, its EU/t over the tier's voltage and amps.
     */
    public boolean tierTooLow() {
        if (web != null) return web.stalled();
        if (gregtech && com.gtnhplanner.data.provider.GtceuProvider.isCard(node))
            return com.gtnhplanner.data.provider.GtceuProvider.run(node, node.machineConfig)
                .tierShort();
        if (!gregtech || !(node.properties.get(com.gtnhplanner.data.provider.GTKeys.EU_PER_TICK) instanceof final Number eut))
            return false;
        final int t = CardDefaults.tierIndex(tier);
        return t >= 0 && eut.longValue() > (8L << (2 * t)) * (multiblock ? Math.max(1, amps) : 1);
    }

    /** Whether a node's port (output or input, by index) has a wire or drawer on it. */
    public interface Wired {

        boolean test(boolean output, int index);
    }

    /** What the solve sends out of or brings into a port with no drawer on it (per second), 0 for none. */
    public interface Extra {

        Extra NONE = (output, index) -> 0;

        double rate(boolean output, int index);
    }

    public static CardModel of(final Node node, final Balancer.NodeBalance balance, final Wired wired) {
        return of(node, balance, wired, Extra.NONE);
    }

    public static CardModel of(final Node node, final Balancer.NodeBalance balance, final Wired wired,
        final Extra extra) {
        if (node.isPower()) return power(node, balance, wired, extra);
        final MachineConfig cfg = node.machineConfig;
        final boolean gregtech = GT_PROFILE.equals(cfg.profileId);
        final EffectResult effect = cfg.computeEffect(node.properties);
        final int duration = Math.max(1, effect.durationTicks());
        final com.gtnhplanner.machines.web.NodeMath.Result web = gregtech
            ? com.gtnhplanner.machines.game.WebEffect.result(node, cfg)
            : null;
        final com.gtnhplanner.machines.game.WebSettings.Coil coil = web == null ? null
            : com.gtnhplanner.machines.game.WebSettings.coil(node, cfg, web);

        final RecipeHandlerRef ref = com.gtnhplanner.nei.RecipeRefs.of(node.recipeId);
        // A crop has no machine in NEI: its harvester (a Crop Manager at a tier, or the Industrial Farm) is a setting.
        final com.gtnhplanner.machines.CropsNh.Setup crop = com.gtnhplanner.machines.game.CropCards.setup(node);
        // A bee's housing is a setting too, and the card is named for its species (BeeCards).
        final com.gtnhplanner.machines.Bees.Setup bee = crop == null ? com.gtnhplanner.machines.game.BeeCards.setup(node)
            : null;
        final List<ItemStack> catalysts = crop != null ? com.gtnhplanner.machines.game.CropCards.harvesterChoices(node)
            : bee != null ? com.gtnhplanner.machines.game.BeeCards.housingChoices() : catalysts(ref);
        ItemStack chosen = crop != null ? com.gtnhplanner.machines.game.CropCards.harvesterStack(crop)
            : bee != null ? com.gtnhplanner.machines.game.BeeCards.housingStack(bee.housing()) : null;
        for (final ItemStack s : crop != null || bee != null ? List.<ItemStack>of() : catalysts) {
            if (CardDefaults.matches(s, node.machineName)) {
                chosen = s;
                break;
            }
        }
        final ItemStack machine = chosen != null ? chosen : catalysts.isEmpty() ? null : catalysts.get(0);
        final String spirit = machine == null ? null
            : com.gtnhplanner.data.provider.mods.OccultismReader.spiritName(CardDefaults.itemKey(machine));
        final String machineName = crop != null ? com.gtnhplanner.machines.game.CropCards.harvesterName(crop)
            : bee != null ? com.gtnhplanner.machines.game.BeeCards.cardName(node)
                : spirit != null ? spirit
                    : machine != null ? machine.getDisplayName() : node.machineName;
        // Some of Create's recipe kinds have no machine in the recipe viewer, which left their cards blank. A block
        // stands in as the picture, and the card keeps the recipe's name.
        final String standIn = machine != null || node.recipeId == null ? null : switch (node.recipeId.category) {
            case "create:sequenced_assembly", "create:item_application" -> "create:deployer";
            case "create:mystery_conversion" -> "create:peculiar_bell";
            default -> null;
        };
        final ItemStack machineStack = standIn == null ? machine : PowerPorts.item(standIn);
        // A steam machine burns steam at no voltage: no tier, as the website has none on its card.
        final boolean steam = gregtech && steam(machineStack);

        final double machines = balance == null ? 0 : balance.operations();
        final List<PortView> inputs = ports(node.inputs, false, balance, wired, extra);
        final List<PortView> outputs = ports(node.outputs, true, balance, wired, extra);

        final CardModel model = new CardModel(
            node,
            machineName,
            catalysts,
            machineStack,
            gregtech,
            steam ? "" : gregtech ? CardDefaults.stringSetting(cfg, "voltage")
                : crop != null ? com.gtnhplanner.machines.CropsNh.tierName(crop.tier()) : "",
            gregtech ? Math.max(1, CardDefaults.intSetting(cfg, "amp")) : 1,
            web != null ? com.gtnhplanner.machines.web.Power.isMultiblock(web.effectiveRecipe())
                : gregtech && CardDefaults.boolSetting(cfg, "gt_multiblock"),
            web != null ? coil == null ? 0 : coil.heat() : gregtech ? CardDefaults.intSetting(cfg, "machine_heat") : 0,
            web != null ? coil != null
                : gregtech && (node.properties.containsKey(com.gtnhplanner.data.provider.GTKeys.COIL_HEAT)
                    || com.gtnhplanner.data.provider.GtceuProvider.isCard(node)
                        && com.gtnhplanner.data.provider.GtceuProvider.machineOf(node)
                            .kind()
                            .coil()),
            web != null ? (int) Math.min(Integer.MAX_VALUE, web.machineParallels())
                : com.gtnhplanner.data.provider.GtceuProvider.isCard(node) ? effect.throughputFactor()
                : gregtech ? Math.max(1, CardDefaults.intSetting(cfg, "parallels"))
                    // NTM's factories, cyclotron and arc furnace run several crafts at once.
                    // And a mod's, where its reader says so.
                    : cfg.profileId.startsWith(com.gtnhplanner.data.provider.NtmProvider.PREFIX)
                        || node.properties.containsKey(com.gtnhplanner.data.provider.mods.ModProvider.READ)
                        ? effect.throughputFactor()
                        : 1,
            inputs,
            outputs,
            duration,
            // A crop draws per harvester, not per crop: its average share (BoardSession.power has the whole draw).
            crop != null ? Math.round(
                com.gtnhplanner.machines.game.CropCards.drawEut(node, Math.max(1, machines)) / Math.max(1, machines))
                // Mana, source and flux are ports, never a draw a tick ({@link #amountPerSecond}).
                : cfg.getProfile()
                    .energyUnit()
                    .amount() ? 0 : effect.energyPerT(),
            machines,
            node.isMachineCountFixed(),
            circuit(ref),
            web != null ? coil == null ? 0 : coil.recipeHeat()
                : node.properties.get(com.gtnhplanner.data.provider.GTKeys.COIL_HEAT) instanceof final Number h
                    ? h.intValue()
                    : 0,
            null,
            web,
            steam && web != null ? steamPerTick(node, cfg)
                : steam && com.gtnhplanner.data.provider.GtceuProvider.isCard(node)
                    ? com.gtnhplanner.data.provider.GtceuProvider.run(node, cfg)
                        .steam()
                    : 0,
            steam);
        model.instant = effect.durationTicks() <= 0;
        return model;
    }

    /**
     * A non-recipe machine: its source's name and machine, one craft a second, and its ports from the model. It draws
     * power only when the model is parasitic (net EU/t below zero).
     */
    private static CardModel power(final Node node, final Balancer.NodeBalance balance, final Wired wired,
        final Extra extra) {
        final PowerSource source = PowerRegistry.get(node.powerSource);
        final PowerModel model = node.powerModel;
        final List<PowerModel.Stat> stats = new ArrayList<>();
        if (model != null) {
            stats.addAll(model.stats());
            stats.addAll(PowerPorts.unported(model));
        }
        return new CardModel(
            node,
            source != null ? source.name() : node.machineName,
            Collections.emptyList(),
            PowerPorts.machineStack(node.powerSource),
            false,
            "",
            1,
            false,
            0,
            false,
            1,
            ports(node.inputs, false, balance, wired, extra),
            ports(node.outputs, true, balance, wired, extra),
            PowerPorts.DURATION_TICKS,
            model == null ? 0 : Math.round(Math.max(0, -model.euPerTick())),
            balance == null ? 0 : balance.operations(),
            node.isMachineCountFixed(),
            null,
            0,
            new PowerView(source, model, stats),
            null,
            0,
            false);
    }

    private static List<PortView> ports(final List<Port<?>> ports, final boolean output,
        final Balancer.NodeBalance balance, final Wired wired, final Extra extra) {
        final List<PortView> views = new ArrayList<>(ports.size());
        for (int i = 0; i < ports.size(); i++) {
            final Port<?> port = ports.get(i);
            final Object value = port.getValue();
            final boolean fluid = port.getType()
                .equals(RecipePropertyAPI.FLUID);
            final double perSecond = balance == null ? 0
                : output ? balance.outputPerSecond(i) : balance.inputPerSecond(i);
            views.add(
                new PortView(
                    i,
                    output,
                    fluid ? port.getDisplayStack() : value instanceof final ItemStack stack ? stack : null,
                    fluid ? (FluidStack) value : null,
                    port.getDisplayName(),
                    port.getChance(),
                    perSecond,
                    port.getAmount() == 0 || wired.test(output, i),
                    com.gtnhplanner.ui.Resources.key(port),
                    Math.min(perSecond, Math.max(0, extra.rate(output, i)))));
        }
        return views;
    }

    /** The machines NEI says run a node's recipe. */
    public static List<ItemStack> catalystsOf(final Node node) {
        return catalysts(com.gtnhplanner.nei.RecipeRefs.of(node.recipeId));
    }

    private static List<ItemStack> catalysts(final RecipeHandlerRef ref) {
        if (ref == null) return Collections.emptyList();
        final List<ItemStack> out = new ArrayList<>();
        for (final PositionedStack ps : RecipeCatalysts.getRecipeCatalysts(ref.handler)) {
            if (ps != null && ps.item != null) out.add(ps.item);
        }
        // A crafting-grid recipe also runs on GT++'s Auto Workbench, each tier its own machine, after NEI's own.
        if (com.gtnhplanner.machines.game.AutoWorkbench.crafts(ref.handler))
            for (final ItemStack awb : com.gtnhplanner.machines.game.AutoWorkbench.stacks()) {
                boolean listed = false;
                for (final ItemStack s : out) listed |= ItemStack.areItemStacksEqual(s, awb);
                if (!listed) out.add(awb);
            }
        return out;
    }

    /** GregTech's programmed circuit is not a port (it is never consumed); read it from NEI's ingredient list. */
    private static ItemStack circuit(final RecipeHandlerRef ref) {
        if (ref == null) return null;
        final IRecipeHandler handler = ref.handler;
        for (final PositionedStack ps : handler.getIngredientStacks(ref.recipeIndex)) {
            if (ps == null || ps.item == null) continue;
            final String name = String.valueOf(Item.itemRegistry.getNameForObject(ps.item.getItem()));
            // GregTech CEu's integrated circuits are components; only its programmed circuit selects a recipe.
            if (name.startsWith("gtceu:") ? name.equals("gtceu:programmed_circuit")
                : name.endsWith("integrated_circuit")) return ps.item;
        }
        return null;
    }
}
