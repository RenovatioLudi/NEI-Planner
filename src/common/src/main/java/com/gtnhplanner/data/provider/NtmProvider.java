package com.gtnhplanner.data.provider;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.gtnhplanner.api.RecipePropertyAPI;
import com.gtnhplanner.compat.jei.NtmRecipeHandler;
import com.gtnhplanner.compat.mc.Item;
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
import com.gtnhplanner.machines.ntm.NtmMachines;
import com.gtnhplanner.ui.card.CardDefaults;

/** HBM's Nuclear Tech Mod: its pages' numbers, and its machines' upgrades in place of GregTech's tiers. */
public final class NtmProvider implements PropertyProvider {

    public static final NtmProvider INSTANCE = new NtmProvider();

    /** Every NTM card's profile: this, then the family's name in lower case. */
    public static final String PREFIX = "ntm:";

    private static final RecipeProperty<NtmMachines.Recipe> RECIPE = RecipeProperty
        .<NtmMachines.Recipe>builder("ntm_recipe", NtmMachines.Recipe.NONE)
        .build();

    private static final String SPEED = "ntm_speed", POWER = "ntm_power", OVERDRIVE = "ntm_overdrive",
        EFFECT = "ntm_effect", GC_SPEED = "ntm_gc_speed";

    /** The families whose time comes from the card when the recipe gives none. */
    private static final Set<NtmMachines.Family> TIMED = Set.of(
        NtmMachines.Family.MODULE,
        NtmMachines.Family.FACTORY,
        NtmMachines.Family.PLAIN,
        NtmMachines.Family.MIXER,
        NtmMachines.Family.WELDER,
        NtmMachines.Family.CRYSTALLIZER,
        NtmMachines.Family.ELECTROLYSER,
        NtmMachines.Family.PYRO,
        NtmMachines.Family.FUSION,
        NtmMachines.Family.MANUAL);

    /** NTM NEXT (26.2, 26.3) rather than NTM Continuum: a few of their machines count differently. */
    private static boolean next;

    private static boolean hooked;

    private NtmProvider() {}

    /** Whether the installed NTM is NEXT; false without NTM. */
    public static boolean next() {
        return next;
    }

    @Override
    public void register() {
        next = exists("com.hbm.NuclearTech");
        com.gtnhplanner.power.PowerResources.namer = com.gtnhplanner.power.game.PowerPorts::displayName;
        RecipePropertyAPI.registerExtractor(NtmRecipeHandler.class, this);
        for (final NtmMachines.Family family : NtmMachines.Family.values()) MachineProfileRegistry.register(profile(family));
        if (hooked) return;
        hooked = true;
        final var before = MachineConfig.nodeEffect;
        MachineConfig.nodeEffect = (node, cfg) -> {
            final NtmMachines.Family family = family(cfg.profileId);
            return family == null ? before.apply(node, cfg) : effect(node, cfg, family);
        };
    }

    @Override
    public String getProfileId(final IRecipeHandler handler, final int recipeIndex) {
        return PREFIX + "plain";
    }

    @Override
    public Map<RecipeProperty<?>, Object> extract(final Node node, final IRecipeHandler handler,
        final int recipeIndex) {
        final Map<RecipeProperty<?>, Object> props = new HashMap<>(
            PropertyProvider.super.extract(node, handler, recipeIndex));
        if (!(handler instanceof final NtmRecipeHandler<?> ntm)) return props;
        final NtmRecipes.Read read = NtmRecipes.read(ntm.raw(recipeIndex));
        final String path = ntm.path();
        if (read.outputs() != null) replaceItems(node.outputs, read.outputs());
        if (read.sawdust() < 1f) secondary(node.outputs, read.sawdust());
        dropTools(node.inputs, path);

        final NtmMachines.Family family = NtmMachines.family(path, machine(node, handler));
        use(node, family);
        if (read.highSpeed()) node.machineConfig.settings.put(GC_SPEED, true);
        if (family == NtmMachines.Family.FUSION && read.duration() > 1) {
            // Only the fuel is listed per tick; the outputs are already per cycle.
            perTick(node.inputs, read.duration());
        }
        props.put(
            RECIPE,
            new NtmMachines.Recipe(
                read.duration(),
                read.power(),
                firstFluid(node.inputs),
                read.productivity(),
                read.operations(),
                batch(node.outputs)));
        if (read.duration() > 0) props.put(RecipePropertyAPI.DURATION_TICKS, read.duration());
        return props;
    }

    /**
     * A furnace card whose chosen machine is NTM's electric furnace runs on that machine's times and draw; off it
     * again, on the furnace's own.
     */
    static void onFurnace(final Node node, final IRecipeHandler handler) {
        if (NtmMachines.family("", machine(node, handler)) == NtmMachines.Family.ELECTRIC_FURNACE)
            use(node, NtmMachines.Family.ELECTRIC_FURNACE);
        else if (family(node.machineConfig.profileId) != null)
            node.machineConfig.profileId = MachineProfileRegistry.defaultId();
    }

    private static NtmMachines.Family family(final String profileId) {
        if (profileId == null || !profileId.startsWith(PREFIX)) return null;
        try {
            return NtmMachines.Family.valueOf(
                profileId.substring(PREFIX.length())
                    .toUpperCase(Locale.ROOT));
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }

    /** Puts the card on a family's profile, its levels within what that machine takes. */
    private static void use(final Node node, final NtmMachines.Family family) {
        final MachineConfig cfg = node.machineConfig;
        cfg.profileId = PREFIX + family.name()
            .toLowerCase(Locale.ROOT);
        for (final SettingDef<?> def : cfg.getProfile()
            .settings()) {
            cfg.settings.putIfAbsent(def.key, def.defaultValue);
            final Object value = cfg.settings.get(def.key);
            if (def.type == Integer.class && value instanceof final Number n) {
                final int clamped = Math.max(def.minInt, Math.min(def.maxInt, n.intValue()));
                if (clamped != n.intValue()) cfg.settings.put(def.key, clamped);
            }
        }
    }

    /** The chosen machine's block ("machine_mixer"), else the page's first; null when it is not NTM's. */
    private static String machine(final Node node, final IRecipeHandler handler) {
        ItemStack first = null, chosen = null;
        for (final PositionedStack s : RecipeCatalysts.getRecipeCatalysts(handler)) {
            if (s == null || s.item == null) continue;
            if (first == null) first = s.item;
            if (CardDefaults.matches(s.item, node.machineName)) {
                chosen = s.item;
                break;
            }
        }
        final ItemStack machine = chosen != null ? chosen : first;
        if (machine == null) return null;
        final String name = String.valueOf(Item.itemRegistry.getNameForObject(machine.getItem()));
        return name.startsWith("hbm:") ? name.substring(4) : null;
    }

    private static MachineProfile profile(final NtmMachines.Family family) {
        final MachineProfile.Builder profile = MachineProfile.builder(PREFIX + family.name()
            .toLowerCase(Locale.ROOT), "NTM")
            .energyUnit(com.gtnhplanner.power.Energy.Unit.HE)
            .setting(Settings.MACHINES.def())
            .setting(Settings.TICK_MODIFIER.def());
        if (TIMED.contains(family)) profile.setting(
            Settings.DURATION_TICKS.def()
                .withVisibility((ctx, s) -> recipe(ctx).duration() <= 0));
        upgrade(profile, SPEED, family.speed, "S");
        upgrade(profile, POWER, family.power, "P");
        upgrade(profile, OVERDRIVE, family.overdrive, "O");
        upgrade(profile, EFFECT, family.effect, "E");
        if (family == NtmMachines.Family.GAS_CENTRIFUGE)
            profile.setting(SettingDef.boolDef(GC_SPEED, false, (v, c) -> v ? "HS" : null));
        return profile.effect((s, ctx) -> result(family, recipe(ctx), s))
            .build();
    }

    private static void upgrade(final MachineProfile.Builder profile, final String key, final int max,
        final String letter) {
        if (max > 0) profile.setting(SettingDef.intDef(key, 0, 0, max, (v, c) -> v > 0 ? letter + v : null));
    }

    private static NtmMachines.Recipe recipe(final RecipeContext ctx) {
        final NtmMachines.Recipe recipe = ctx.getOrDefault(RECIPE, NtmMachines.Recipe.NONE);
        return recipe != null ? recipe : NtmMachines.Recipe.NONE;
    }

    private static EffectResult result(final NtmMachines.Family family, final NtmMachines.Recipe recipe,
        final Map<String, Object> s) {
        final NtmMachines.Upgrades up = new NtmMachines.Upgrades(
            MachineProfile.getInt(s, SPEED, 0),
            MachineProfile.getInt(s, POWER, 0),
            MachineProfile.getInt(s, OVERDRIVE, 0),
            MachineProfile.getInt(s, EFFECT, 0),
            MachineProfile.getBool(s, GC_SPEED, false));
        final NtmMachines.Run run = NtmMachines
            .run(family, recipe, up, next, MachineProfile.getInt(s, Settings.DURATION_TICKS.key(), 0));
        return new EffectResult(0, 0, run.parallel()).exact(run.ticks(), run.hePerTick());
    }

    private static EffectResult effect(final Node node, final MachineConfig cfg, final NtmMachines.Family family) {
        final NtmMachines.Recipe recipe = recipe(new RecipeContext(node.properties));
        final EffectResult result = result(family, recipe, cfg.settings);
        // The tick rate setting speeds the whole machine up, as it does on every card.
        final int tickRate = MachineProfile.getInt(cfg.settings, Settings.TICK_MODIFIER.key(), 100);
        if (tickRate > 0 && tickRate != 100)
            result.exact(result.duration() * 100.0 / tickRate, result.energy() * tickRate / 100.0);
        final int level = MachineProfile.getInt(cfg.settings, EFFECT, 0);
        if (family != NtmMachines.Family.CRYSTALLIZER || level <= 0 || recipe.productivity() <= 0) return result;
        final double keeps = NtmMachines.run(
            family,
            recipe,
            new NtmMachines.Upgrades(0, 0, 0, level, false),
            next,
            0)
            .itemInput();
        final double[] inputs = new double[node.inputs.size()];
        for (int i = 0; i < inputs.length; i++) inputs[i] = node.inputs.get(i)
            .getValue() instanceof ItemStack ? keeps : 1;
        return result.multipliers(inputs, null);
    }

    /** JEI shows a weighted slot's every item in one; the recipe says which come out how often. */
    private static void replaceItems(final List<Port<?>> ports, final List<NtmRecipes.Chanced> items) {
        int at = 0;
        while (at < ports.size() && !(ports.get(at)
            .getValue() instanceof ItemStack)) at++;
        ports.removeIf(p -> p.getValue() instanceof ItemStack);
        final List<Port<?>> made = new ArrayList<>();
        for (final NtmRecipes.Chanced c : items) {
            final ItemStack stack = ItemStack.of(c.stack());
            if (stack != null) made.add(new Port<>(RecipePropertyAPI.ITEM, stack, c.chance()));
        }
        ports.addAll(Math.min(at, ports.size()), made);
    }

    /** Every item output after the first comes out {@code chance} of the time (the sawmill's sawdust). */
    private static void secondary(final List<Port<?>> ports, final float chance) {
        boolean first = true;
        for (final Port<?> port : ports) {
            if (!(port.getValue() instanceof ItemStack)) continue;
            if (!first) port.setChance(chance);
            first = false;
        }
    }

    /** Slots NTM shows as inputs that a craft does not use up: press stamps, anvils, a centrifuge's battery. */
    private static void dropTools(final List<Port<?>> inputs, final String path) {
        inputs.removeIf(port -> {
            if (!(port.getValue() instanceof final ItemStack stack)) return false;
            if (path.equals("gas_centrifuge")) return true;
            final String name = String.valueOf(Item.itemRegistry.getNameForObject(stack.getItem()));
            return path.equals("press") && name.startsWith("hbm:stamp_")
                || path.startsWith("anvil") && name.startsWith("hbm:anvil_");
        });
    }

    /** The fusion torus's fluid amounts are per tick: a craft takes them every tick it lasts. */
    @SuppressWarnings("unchecked")
    private static void perTick(final List<Port<?>> ports, final int ticks) {
        for (final Port<?> port : ports) {
            if (port.getType() != RecipePropertyAPI.FLUID) continue;
            final Port<com.gtnhplanner.compat.mc.FluidStack> fluid = (Port<com.gtnhplanner.compat.mc.FluidStack>) port;
            fluid.getValue().amount = (int) Math.min(Integer.MAX_VALUE, (long) fluid.getValue().amount * ticks);
        }
    }

    private static int firstFluid(final List<Port<?>> inputs) {
        for (final Port<?> port : inputs) if (port.getType() == RecipePropertyAPI.FLUID) return port.getAmount();
        return 0;
    }

    /** How much of one stack an arc furnace's slot holds: what its product still fits in a slot. */
    private static int batch(final List<Port<?>> outputs) {
        for (final Port<?> port : outputs) if (port.getValue() instanceof final ItemStack stack)
            return Math.max(1, stack.vanilla()
                .getMaxStackSize() / Math.max(1, port.getAmount()));
        return 64;
    }

    private static boolean exists(final String name) {
        try {
            Class.forName(name, false, NtmProvider.class.getClassLoader());
            return true;
        } catch (final ClassNotFoundException e) {
            return false;
        }
    }
}
