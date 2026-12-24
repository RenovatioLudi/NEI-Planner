package com.gtnhplanner.data.provider;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.gtnhplanner.api.RecipePropertyAPI;
import com.gtnhplanner.compat.gtceu.GtceuGame;
import com.gtnhplanner.compat.jei.GtRecipeHandler;
import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.nei.IRecipeHandler;
import com.gtnhplanner.compat.nei.PositionedStack;
import com.gtnhplanner.compat.nei.RecipeCatalysts;
import com.gtnhplanner.data.MachineConfig;
import com.gtnhplanner.data.MachineProfile;
import com.gtnhplanner.data.MachineProfileRegistry;
import com.gtnhplanner.data.RecipeContext;
import com.gtnhplanner.data.SettingDef;
import com.gtnhplanner.data.Settings;
import com.gtnhplanner.data.effect.EffectResult;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.flowchart.Port;
import com.gtnhplanner.data.properties.PropertyProvider;
import com.gtnhplanner.data.properties.RecipeProperty;
import com.gtnhplanner.machines.gtceu.GtceuMachines;
import com.gtnhplanner.ui.card.CardDefaults;
import com.gtnhplanner.ui.card.CardModel;

/**
 * GregTech CEu Modern: each recipe's EU/t and time, run through the tiers, overclocks, coils and parallels of the
 * machine the card has chosen. Smelting on a GregTech furnace is such a card too.
 */
public final class GtceuProvider implements PropertyProvider {

    public static final GtceuProvider INSTANCE = new GtceuProvider();

    /** The setting of a multiblock's parallel hatch, 1 without one. */
    public static final String PARALLEL_HATCH = "gt_parallel_hatch";

    private static final GtceuMachines.Kind UNKNOWN = GtceuMachines.Kind.SINGLE;

    private static final RecipeProperty<GtceuMachines.Recipe> RECIPE = RecipeProperty
        .<GtceuMachines.Recipe>builder("gtceu_recipe", GtceuMachines.Recipe.NONE)
        .build();
    private static final RecipeProperty<GtceuGame.MachineInfo> MACHINE = RecipeProperty
        .<GtceuGame.MachineInfo>builder("gtceu_machine", new GtceuGame.MachineInfo(UNKNOWN, 1))
        .build();
    /** By port: every entry it shows, as amount, chance, max chance and boost, where an overclock boosts one. */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static final RecipeProperty<Map<String, List<int[]>>> CHANCES = (RecipeProperty) RecipeProperty
        .<Map>builder("gtceu_chances", Map.of())
        .build();

    private GtceuProvider() {}

    @Override
    public void register() {
        if (!GtceuGame.loaded()) return;
        RecipePropertyAPI.registerExtractor(GtRecipeHandler.class, this);
        MachineProfileRegistry.register(profile());
        final var before = MachineConfig.nodeEffect;
        MachineConfig.nodeEffect = (node, cfg) -> isCard(node, cfg) ? effect(node, cfg) : before.apply(node, cfg);
    }

    @Override
    public String getProfileId(final IRecipeHandler handler, final int recipeIndex) {
        return CardModel.GT_PROFILE;
    }

    @Override
    public Map<RecipeProperty<?>, Object> extract(final Node node, final IRecipeHandler handler,
        final int recipeIndex) {
        final Map<RecipeProperty<?>, Object> props = new HashMap<>(
            PropertyProvider.super.extract(node, handler, recipeIndex));
        if (!(handler instanceof final GtRecipeHandler<?> gt)) return props;
        final GtceuGame.Read read = GtceuGame.read(gt.raw(recipeIndex));
        final Map<String, List<int[]>> chances = new HashMap<>();
        apply(node.inputs, read.inputs(), "in ", chances);
        apply(node.outputs, read.outputs(), "out ", chances);
        final GtceuGame.MachineInfo machine = GtceuGame.machine(catalyst(node, handler));
        put(props, read.recipe(), machine != null ? machine : MACHINE.getDefaultValue());
        if (!chances.isEmpty()) props.put(CHANCES, chances);
        return props;
    }

    private static void put(final Map<RecipeProperty<?>, Object> props, final GtceuMachines.Recipe recipe,
        final GtceuGame.MachineInfo machine) {
        props.put(RECIPE, recipe);
        props.put(MACHINE, machine);
        props.put(RecipePropertyAPI.DURATION_TICKS, recipe.duration());
        props.put(GTKeys.EU_PER_TICK, recipe.eut());
        props.put(GTKeys.TOTAL_EU, recipe.eut() * recipe.duration());
        if (recipe.heat() > 0) props.put(GTKeys.COIL_HEAT, recipe.heat());
    }

    /**
     * A furnace card whose chosen machine is a GregTech furnace or the multi smelter becomes a GregTech card, at 4
     * EU/t for the furnace's own time; off it again, a plain one.
     */
    static void onFurnace(final Node node, final IRecipeHandler handler, final Map<RecipeProperty<?>, Object> props) {
        if (!GtceuGame.loaded()) return;
        final GtceuGame.MachineInfo machine = GtceuGame.machine(catalyst(node, handler));
        final MachineConfig cfg = node.machineConfig;
        if (machine == null) {
            if (CardModel.GT_PROFILE.equals(cfg.profileId)) cfg.profileId = MachineProfileRegistry.defaultId();
            return;
        }
        final int ticks = props.get(RecipePropertyAPI.DURATION_TICKS) instanceof final Number n ? n.intValue() : 200;
        put(props, new GtceuMachines.Recipe(4, 1, ticks, 0, false, 0), machine);
        final boolean entering = !CardModel.GT_PROFILE.equals(cfg.profileId);
        cfg.profileId = CardModel.GT_PROFILE;
        for (final SettingDef<?> def : cfg.getProfile()
            .settings()) cfg.settings.putIfAbsent(def.key, def.defaultValue);
        if (machine.kind() == GtceuMachines.Kind.SINGLE) {
            if (machine.tier() < CardDefaults.TIERS.length)
                cfg.settings.put("voltage", CardDefaults.TIERS[machine.tier()]);
            cfg.settings.put("gt_multiblock", false);
        } else if (entering && machine.kind()
            .multiblock()) {
                if ("OFF".equals(cfg.getString("voltage"))) cfg.settings.put("voltage", "LV");
                cfg.settings.put("gt_multiblock", true);
                cfg.settings.put("amp", Math.max(2, cfg.getInt("amp")));
                if (machine.kind()
                    .coil() && cfg.getInt("machine_heat") <= 0
                    && !GtceuGame.coils()
                        .isEmpty())
                    cfg.settings.put(
                        "machine_heat",
                        GtceuGame.coils()
                            .get(0)
                            .heat());
            }
    }

    /** Whether the card runs on GregTech CEu's maths. */
    public static boolean isCard(final Node node) {
        return isCard(node, node.machineConfig);
    }

    private static boolean isCard(final Node node, final MachineConfig cfg) {
        return CardModel.GT_PROFILE.equals(cfg.profileId) && node.properties.get(RECIPE) != null;
    }

    /** The card's machine, as the last read saw it. */
    public static GtceuGame.MachineInfo machineOf(final Node node) {
        return new RecipeContext(node.properties).getOrDefault(MACHINE, MACHINE.getDefaultValue());
    }

    /** What the card's machine does with its recipe at its settings. */
    public static GtceuMachines.Run run(final Node node, final MachineConfig cfg) {
        return run(new RecipeContext(node.properties), cfg.settings);
    }

    /** The coil temperature the card's recipe needs from its coil, after what its hatch tier adds. */
    public static int heatNeeded(final Node node) {
        final int heat = node.properties.get(GTKeys.COIL_HEAT) instanceof final Number n ? n.intValue() : 0;
        if (heat <= 0 || !isCard(node)) return heat;
        final MachineConfig cfg = node.machineConfig;
        return heat - GtceuMachines.heatBonus(
            machineOf(node).kind(),
            CardDefaults.tierIndex(cfg.getString("voltage")),
            cfg.getInt("amp"));
    }

    /** How good a default {@code stack} is for the card's recipe, lower first; not a GregTech machine, last. */
    public static int defaultRank(final net.minecraft.world.item.ItemStack stack, final Node node,
        final int recipeTier) {
        final GtceuGame.MachineInfo info = GtceuGame.machine(stack);
        if (info == null) return Integer.MAX_VALUE - 1;
        return GtceuMachines.defaultRank(
            info.kind(),
            info.tier(),
            recipeTier,
            new RecipeContext(node.properties).getOrDefault(RECIPE, GtceuMachines.Recipe.NONE)
                .startEu());
    }

    private static GtceuMachines.Run run(final RecipeContext ctx, final Map<String, Object> s) {
        final GtceuMachines.Recipe recipe = ctx.getOrDefault(RECIPE, GtceuMachines.Recipe.NONE);
        final GtceuGame.MachineInfo machine = ctx.getOrDefault(MACHINE, MACHINE.getDefaultValue());
        final GtceuMachines.Kind kind = machine.kind();
        int tier = CardDefaults.tierIndex(MachineProfile.getString(s, "voltage", "OFF"));
        if (tier < 0) tier = Math.max(1, GtceuMachines.tierOf(recipe.voltage()));
        if (kind == GtceuMachines.Kind.FUSION) tier = machine.tier();
        final int heat = MachineProfile.getInt(s, "machine_heat", 0);
        final GtceuGame.CoilInfo coil = kind.coil() ? GtceuGame.coil(heat) : null;
        return GtceuMachines.run(
            recipe,
            new GtceuMachines.Setup(
                kind,
                tier,
                MachineProfile.getInt(s, "amp", 1),
                MachineProfile.getInt(s, PARALLEL_HATCH, 1),
                coil == null ? heat : coil.heat(),
                coil == null ? 1 : coil.level(),
                coil == null ? 1 : coil.discount(),
                coil == null ? 0 : coil.tier()));
    }

    private static EffectResult effect(final Node node, final MachineConfig cfg) {
        final GtceuMachines.Run run = run(node, cfg);
        final EffectResult result = new EffectResult(0, 0, run.parallel()).exact(run.ticks(), run.eut());
        final RecipeContext ctx = new RecipeContext(node.properties);
        final Map<String, List<int[]>> chances = ctx.getOrDefault(CHANCES, Map.of());
        if (chances == null || chances.isEmpty() || run.ocs() <= 0) return result;
        final long eut = ctx.getOrDefault(RECIPE, GtceuMachines.Recipe.NONE)
            .eut();
        return result.multipliers(
            boosts(node.inputs, "in ", chances, eut, run.ocs()),
            boosts(node.outputs, "out ", chances, eut, run.ocs()));
    }

    /** Each port's expected amount after overclocks over what it is before them. */
    private static double[] boosts(final List<Port<?>> ports, final String side, final Map<String, List<int[]>> chances,
        final long eut, final int ocs) {
        final double[] out = new double[ports.size()];
        for (int i = 0; i < out.length; i++) {
            double before = 0, after = 0;
            for (final int[] c : chances.getOrDefault(side + ports.get(i)
                .key(), List.of())) {
                before += (double) c[0] * c[1] / c[2];
                after += (double) c[0] * GtceuMachines.boostedChance(c[1], c[2], c[3], eut, ocs) / c[2];
            }
            out[i] = before > 0 ? after / before : 1;
        }
        return out;
    }

    /**
     * JEI shows everything a recipe lists; the GTRecipe says which of it is consumed and how often the rest comes. Each
     * entry claims the first port that shows one of its choices: a non-consumed one leaves the card, a chanced one gets
     * its chance.
     */
    private static void apply(final List<Port<?>> ports, final List<GtceuGame.Content> contents, final String side,
        final Map<String, List<int[]>> chances) {
        final List<Port<?>> claimed = new ArrayList<>(), dropped = new ArrayList<>();
        final Map<String, List<int[]>> entries = new HashMap<>();
        for (final GtceuGame.Content content : contents) {
            for (final Port<?> port : ports) {
                if (claimed.contains(port) || !shows(port, content)) continue;
                claimed.add(port);
                if (content.chance() <= 0) dropped.add(port);
                else {
                    final boolean chanced = content.chance() < content.max();
                    if (chanced) port.setChance((float) content.chance() / content.max());
                    // The card merges ports of one item, so what a boost changes is kept per entry.
                    entries.computeIfAbsent(side + port.key(), k -> new ArrayList<>())
                        .add(
                            new int[] { port.getAmount(), chanced ? content.chance() : content.max(), content.max(),
                                chanced ? content.boost() : 0 });
                }
                break;
            }
        }
        entries.forEach((key, list) -> {
            if (list.stream()
                .anyMatch(c -> c[3] != 0)) chances.put(key, list);
        });
        ports.removeIf(dropped::contains);
    }

    private static boolean shows(final Port<?> port, final GtceuGame.Content content) {
        if (port.getValue() instanceof final ItemStack stack)
            return content.item() != null && content.item()
                .test(stack.vanilla());
        if (port.getValue() instanceof final FluidStack fluid) return content.fluids()
            .contains(
                fluid.getFluid()
                    .vanilla());
        return false;
    }

    /** The chosen machine, else the page's first. */
    private static net.minecraft.world.item.ItemStack catalyst(final Node node, final IRecipeHandler handler) {
        ItemStack first = null;
        for (final PositionedStack s : RecipeCatalysts.getRecipeCatalysts(handler)) {
            if (s == null || s.item == null) continue;
            if (CardDefaults.matches(s.item, node.machineName)) return s.item.vanilla();
            if (first == null) first = s.item;
        }
        return first == null ? null : first.vanilla();
    }

    private static MachineProfile profile() {
        return MachineProfile.builder(CardModel.GT_PROFILE, "GregTech")
            .setting(Settings.VOLTAGE.def())
            .setting(Settings.AMP.def())
            .setting(Settings.MACHINES.def())
            // The machine block says whether it is a multiblock, so there is nothing to toggle.
            .setting(
                Settings.GT_MULTIBLOCK.def()
                    .withVisibility((ctx, s) -> false))
            .setting(Settings.MACHINE_HEAT.def())
            .setting(
                SettingDef.intDef(PARALLEL_HATCH, 1, 1, 256, (v, c) -> v > 1 ? "∥" + v : null)
                    .withVisibility(
                        (ctx, s) -> ctx.getOrDefault(MACHINE, MACHINE.getDefaultValue())
                            .kind()
                            .parallelHatch()))
            .effect((s, ctx) -> {
                final GtceuMachines.Run run = run(ctx, s);
                return new EffectResult(0, 0, run.parallel()).exact(run.ticks(), run.eut());
            })
            .build();
    }
}
