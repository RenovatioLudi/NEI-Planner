package com.gtnhplanner.data.provider.mods;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import net.minecraft.world.level.ItemLike;

import com.gtnhplanner.api.RecipePropertyAPI;
import com.gtnhplanner.compat.jei.ModRecipeHandler;
import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.Item;
import com.gtnhplanner.data.MachineProfile;
import com.gtnhplanner.data.MachineProfileRegistry;
import com.gtnhplanner.data.SettingDef;
import com.gtnhplanner.data.effect.EffectResult;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.flowchart.Port;
import com.gtnhplanner.power.Energy;

/**
 * Modern Industrialization's machine pages. A recipe has a base EU/t and a base duration; how fast it runs depends on
 * the machine the card is set to, its upgrades and its efficiency bar. The forge hammer and the pages that are not a
 * craft (fuels, multiblock materials, neutron and thermal interactions) are left to the generic handler.
 */
public final class ModernIndustrializationReader extends ModReader {

    private static final String NAMESPACE = "modern_industrialization:";

    private static final Set<String> NOT_MACHINES = Set
        .of("forge_hammer", "fluid_fuels", "multiblock_shapes", "neutron_interaction", "thermal_interaction");

    private static final Set<String> STEAM_MULTIBLOCKS = Set.of("coke_oven", "steam_blast_furnace", "steam_quarry");

    private static final Set<String> MULTIBLOCKS = Set.of(
        "electric_quarry",
        "vacuum_freezer",
        "oil_drilling_rig",
        "distillation_tower",
        "heat_exchanger",
        "pressurizer",
        "implosion_compressor");

    /** The single blocks that only come electric, and so have no "electric_" before their name. */
    private static final Set<String> ELECTRIC_ONLY = Set
        .of("assembler", "centrifuge", "chemical_reactor", "distillery", "electrolyzer", "polarizer");

    private static final String GUNPOWDER = "mi_gunpowder", STEEL_HATCH = "mi_steel_hatch", UPGRADE = "mi_upgrade",
        UPGRADES = "mi_upgrades", RAMP = "mi_ramp";

    private static final String NO_UPGRADE = "None";

    private static final List<String> UPGRADE_TIERS = List
        .of(NO_UPGRADE, "Basic", "Advanced", "Turbo", "Highly advanced", "Quantum");

    /** The extra EU/t of one upgrade of each tier, for when the mod does not say. */
    //#if 1.20.1
    private static final long[] UPGRADE_EU = { 0, 2, 8, 32, 128, 999_999_999 };
    //#else
    private static final long[] UPGRADE_EU = { 0, 2, 16, 64, 512, 999_999_999 };
    //#endif

    /** A kind of machine: the EU/t it starts at and the most it takes without upgrades. */
    private enum Kind {

        BRONZE(2, 2),
        STEEL(4, 4),
        ELECTRIC(8, 32),
        /** With bronze hatches; a steel hatch makes it 4. */
        STEAM_MULTI(2, 2),
        MULTIBLOCK(8, 128),
        FUSION(128_000, Integer.MAX_VALUE);

        final long base, max;

        Kind(final long base, final long max) {
            this.base = base;
            this.max = max;
        }

        String profile() {
            return "mi:" + name().toLowerCase(Locale.ROOT);
        }

        static Kind of(final String profile) {
            return valueOf(
                profile.substring(3)
                    .toUpperCase(Locale.ROOT));
        }

        boolean steam() {
            return this == BRONZE || this == STEEL || this == STEAM_MULTI;
        }

        boolean upgradable() {
            return this == ELECTRIC || this == MULTIBLOCK;
        }
    }

    @Override
    public boolean takes(final String uid) {
        return uid.startsWith(NAMESPACE) && !NOT_MACHINES.contains(uid.substring(NAMESPACE.length()));
    }

    @Override
    public void register() {
        for (final Kind kind : Kind.values()) {
            final MachineProfile.Builder builder = profile(kind.profile(), "Modern Industrialization", Energy.Unit.EU);
            if (kind.steam()) builder.setting(SettingDef.boolDef(GUNPOWDER, false, (v, c) -> v ? "GP" : null));
            if (kind == Kind.STEAM_MULTI)
                builder.setting(SettingDef.boolDef(STEEL_HATCH, false, (v, c) -> v ? "Steel" : null));
            if (kind.upgradable()) {
                builder.setting(
                    SettingDef.enumDef(
                        UPGRADE,
                        NO_UPGRADE,
                        UPGRADE_TIERS,
                        (v, c) -> NO_UPGRADE.equals(v) ? null : v + " ×" + Math.max(1, c.getInt(UPGRADES))));
                builder.setting(SettingDef.intDef(UPGRADES, 1, 1, 64));
            }
            if (!kind.steam()) builder.setting(SettingDef.boolDef(RAMP, true, (v, c) -> v ? null : "Cold"));
            MachineProfileRegistry.register(builder.build());
        }
    }

    @Override
    public Numbers read(final Node node, final ModRecipeHandler<?> page, final int number) {
        final Object recipe = page.raw(number);
        adjust(node.inputs, RecipePropertyAPI.ITEM, Reflect.get(recipe, "itemInputs"), true);
        adjust(node.inputs, RecipePropertyAPI.FLUID, Reflect.get(recipe, "fluidInputs"), true);
        adjust(node.outputs, RecipePropertyAPI.ITEM, Reflect.get(recipe, "itemOutputs"), false);
        adjust(node.outputs, RecipePropertyAPI.FLUID, Reflect.get(recipe, "fluidOutputs"), false);
        final Kind kind = machine(
            node,
            page.uid()
                .substring(NAMESPACE.length()));
        return new Numbers(
            kind.profile(),
            (int) Reflect.number(recipe, "duration", 0),
            Reflect.number(recipe, "eu", 0),
            0,
            Energy.Unit.EU);
    }

    /** The time and draw of a machine that never stops: its efficiency bar full unless the card says cold. */
    @Override
    public EffectResult effect(final Numbers numbers, final Map<String, Object> settings) {
        final int duration = ticks(numbers, settings);
        final long eu = Math.round(numbers.energy());
        if (duration <= 0 || eu <= 0) return super.effect(numbers, settings);
        final Kind kind = Kind.of(numbers.profile());
        final long boost = kind.steam() && MachineProfile.getBool(settings, GUNPOWDER, false) ? 2 : 1;
        long base = kind.base, max = kind.max;
        if (kind == Kind.STEAM_MULTI
            && (MachineProfile.getBool(settings, STEEL_HATCH, false) || eu > kind.max * boost))
            base = max = Kind.STEEL.max;
        base *= boost;
        max *= boost;
        if (kind.upgradable()) {
            final String upgrade = MachineProfile.getString(settings, UPGRADE, NO_UPGRADE);
            max += upgradeEu(upgrade) * Math.max(1, MachineProfile.getInt(settings, UPGRADES, 1));
        }
        // A recipe above what the machine takes does not start without more upgrades: count just enough of them.
        max = Math.max(max, eu);
        base = Math.max(base, eu);
        final long total = eu * duration;
        final long perTick = Math.min(total, MachineProfile.getBool(settings, RAMP, true) ? max : Math.min(base, max));
        final long ticks = (total + perTick - 1) / perTick;
        return new EffectResult(0, 0, 1).exact(ticks, (double) total / ticks);
    }

    /** The machine chosen on the card, else the one the category is named after. */
    private static Kind machine(final Node node, final String category) {
        final String prefix = "item:" + NAMESPACE;
        final String name = node.machineName;
        Kind kind = null;
        // "item:modern_industrialization:electric_mixer:0"
        if (name != null && name.startsWith(prefix) && name.lastIndexOf(':') > prefix.length())
            kind = kind(name.substring(prefix.length(), name.lastIndexOf(':')));
        if (kind == null) kind = kind(category);
        // A category another mod or a script added: taken as an electric single block.
        return kind != null ? kind : Kind.ELECTRIC;
    }

    /** The kind of a machine or category by its name; null when the name is not one of the mod's. */
    private static Kind kind(final String path) {
        if (path.startsWith("electric_blast_furnace") || MULTIBLOCKS.contains(path)) return Kind.MULTIBLOCK;
        if (STEAM_MULTIBLOCKS.contains(path)) return Kind.STEAM_MULTI;
        if (path.equals("fusion_reactor")) return Kind.FUSION;
        if (path.startsWith("bronze_")) return Kind.BRONZE;
        if (path.startsWith("steel_")) return Kind.STEEL;
        if (path.startsWith("electric_") || ELECTRIC_ONLY.contains(path)) return Kind.ELECTRIC;
        return null;
    }

    /**
     * Sets the chances of the ports of one type from the recipe's entries, which JEI shows in the same order, and drops
     * the inputs with chance 0: they have to be there but are never used up.
     */
    private static void adjust(final List<Port<?>> ports, final Object type, final Object entries,
        final boolean input) {
        if (!(entries instanceof final List<?> list)) return;
        final List<Port<?>> own = new ArrayList<>();
        for (final Port<?> port : ports) if ((Object) port.getType() == type) own.add(port);
        // A slot JEI left empty would shift the rest onto the wrong entries.
        if (own.size() != list.size()) return;
        for (int i = 0; i < own.size(); i++) {
            final Object entry = list.get(i);
            final Port<?> port = own.get(i);
            final float chance = (float) Reflect.number(entry, "probability", 1);
            if (input && chance <= 0) {
                ports.remove(port);
                continue;
            }
            port.setChance(chance);
            //#if 1.20.1
            // These recipes count droplets, 81 to the mB; the Forge port hands them to JEI as if they were mB.
            if (port.getValue() instanceof final FluidStack fluid) {
                final double mb = Reflect.number(entry, "amount", 0) / 81.0;
                if (mb > 0) {
                    fluid.amount = (int) Math.max(1, Math.round(mb));
                    if (mb != fluid.amount) port.setExactAmount(mb);
                }
            }
            //#endif
        }
    }

    /** The extra EU/t of one upgrade, as the mod has it now (a data pack or script may change it). */
    private static long upgradeEu(final String upgrade) {
        final int tier = UPGRADE_TIERS.indexOf(upgrade);
        if (tier <= 0) return 0;
        final String id = NAMESPACE + upgrade.toLowerCase(Locale.ROOT)
            .replace(' ', '_') + "_upgrade";
        if (Item.itemRegistry.getObject(id) instanceof final Item item) {
            try {
                final Object eu = Class.forName("aztech.modern_industrialization.machines.components.UpgradeComponent")
                    .getMethod("getExtraEu", ItemLike.class)
                    .invoke(null, item.vanilla());
                if (eu instanceof final Number n && n.longValue() > 0) return n.longValue();
            } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
                return UPGRADE_EU[tier];
            }
        }
        return UPGRADE_EU[tier];
    }
}
