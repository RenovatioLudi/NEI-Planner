package com.gtnhplanner.ui.card;

import java.util.List;

import com.gtnhplanner.compat.mc.Item;
import com.gtnhplanner.compat.gtceu.GtceuGame;
import com.gtnhplanner.compat.mc.ItemStack;

import com.gtnhplanner.data.MachineConfig;
import com.gtnhplanner.data.SettingDef;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.provider.GTKeys;
import com.gtnhplanner.data.provider.GtceuProvider;
import com.gtnhplanner.machines.gtceu.GtceuMachines;
import com.gtnhplanner.ui.gt.GtCoils;
import com.gtnhplanner.ui.gt.GtMachines;

import com.gtnhplanner.compat.nei.PositionedStack;
import com.gtnhplanner.compat.nei.RecipeCatalysts;
import com.gtnhplanner.compat.nei.RecipeHandlerRef;

/**
 * Sensible starting settings for a recipe that just landed on the board, and the small vocabulary for the machine
 * choice that is saved with it.
 */
public final class CardDefaults {

    /** GregTech's tiers in setting order (the voltage setting also accepts "OFF"). */
    public static final String[] TIERS = { "ULV", "LV", "MV", "HV", "EV", "IV", "LuV", "ZPM", "UV", "UHV", "UEV", "UIV",
        "UMV", "UXV", "MAX" };

    private CardDefaults() {}

    /**
     * GregTech recipes start at their own tier (no overclock), as a multiblock when the first machine that runs
     * them is one, and with the lowest coil that is hot enough.
     */
    public static void apply(final Node node) {
        final MachineConfig cfg = node.machineConfig;
        if (!CardModel.GT_PROFILE.equals(cfg.profileId)) return;
        if (GtceuProvider.isCard(node)) {
            applyCeu(node);
            return;
        }
        if ("OFF".equals(stringSetting(cfg, "voltage"))) {
            final Object eut = node.properties.get(GTKeys.EU_PER_TICK);
            cfg.setString("voltage", TIERS[recipeTier(eut instanceof Number n ? n.longValue() : 0)]);
        }
        final ItemStack machine = firstCatalyst(node);
        final GtMachines.Kind kind = GtMachines.of(machine);
        if (kind != null && kind.multiblock()) cfg.setBoolean("gt_multiblock", true);
        if (machine != null) node.machineName = itemKey(machine);
        final Object heat = node.properties.get(GTKeys.COIL_HEAT);
        if (heat instanceof final Number h && h.intValue() > 0 && intSetting(cfg, "machine_heat") <= 0) {
            for (final GtCoils.Coil coil : GtCoils.all()) {
                if (coil.heat() >= h.intValue()) {
                    cfg.setInt("machine_heat", coil.heat());
                    break;
                }
            }
        }
    }

    /**
     * A GregTech CEu card: the best default machine for the recipe (GtceuMachines.defaultRank), its own tier when it
     * runs at one, else the recipe's (no overclock) with one energy hatch, and the lowest coil that is hot enough.
     */
    private static void applyCeu(final Node node) {
        final MachineConfig cfg = node.machineConfig;
        final Object eut = node.properties.get(GTKeys.EU_PER_TICK);
        final int recipe = recipeTier(eut instanceof final Number n ? n.longValue() : 0);
        ItemStack machine = null;
        int best = Integer.MAX_VALUE;
        for (final ItemStack s : catalysts(node)) {
            final int rank = GtceuProvider.defaultRank(s.vanilla(), node, recipe);
            if (rank < best) {
                machine = s;
                best = rank;
            }
        }
        if (machine != null) node.machineName = itemKey(machine);
        final GtMachines.Kind kind = GtMachines.of(machine);
        final boolean multiblock = kind != null && kind.multiblock();
        final int ownTier = ownTier(machine);
        cfg.settings.put("voltage", TIERS[ownTier >= 0 ? ownTier : Math.max(1, recipe)]);
        cfg.settings.put("gt_multiblock", multiblock);
        if (multiblock) cfg.settings.put("amp", Math.max(2, intSetting(cfg, "amp")));
        node.refresh();
        seedCoil(node);
    }

    /** The tier a GregTech CEu machine runs at whatever its hatches: a single block's or a fusion reactor's; else -1. */
    private static int ownTier(final ItemStack machine) {
        final GtceuGame.MachineInfo info = machine == null ? null : GtceuGame.machine(machine.vanilla());
        if (info == null || info.tier() >= TIERS.length) return -1;
        return info.kind() == GtceuMachines.Kind.SINGLE || info.kind() == GtceuMachines.Kind.FUSION ? info.tier() : -1;
    }

    /** A coil machine without a coil gets the lowest one hot enough for its recipe, else the hottest. */
    private static void seedCoil(final Node node) {
        if (!GtceuProvider.machineOf(node)
            .kind()
            .coil() || intSetting(node.machineConfig, "machine_heat") > 0) return;
        final int needed = GtceuProvider.heatNeeded(node);
        GtCoils.Coil pick = null;
        for (final GtCoils.Coil c : GtCoils.all()) {
            pick = c;
            if (c.heat() >= needed) break;
        }
        if (pick != null) node.machineConfig.setInt("machine_heat", pick.heat());
    }

    /**
     * A new GregTech card's hatches as the website seeds them (machines/web HatchInput): a multiblock at its recipe's
     * tier with whole amps enough for every structural parallel. Nothing for a singleblock or a card the website's
     * maths do not cover.
     */
    public static void seedHatches(final Node node) {
        final com.gtnhplanner.machines.web.Web.Recipe recipe = com.gtnhplanner.machines.game.WebEffect.recipe(node);
        if (recipe == null) return;
        final com.gtnhplanner.machines.web.Web.Node fresh = fresh(node, recipe);
        if (!com.gtnhplanner.machines.web.NodeMath.covers(recipe, fresh)) return;
        final com.gtnhplanner.machines.web.HatchInput.Hatches h = com.gtnhplanner.machines.web.HatchInput
            .seed(recipe, fresh);
        if (h == null) return;
        node.machineConfig.setString("voltage", h.tier());
        node.machineConfig.setInt("amp", (int) Math.max(1, Math.min(PowerPanel.MAX_AMPS, h.amps())));
    }

    /**
     * Runs the recipe on another machine, carrying the voltage as the website does: a multiblock becoming a single
     * block takes its hatch tier, a single block becoming a multiblock one hatch of its tier.
     */
    public static void switchMachine(final Node node, final ItemStack machine, final boolean gregtech) {
        final com.gtnhplanner.machines.web.Web.Recipe recipe = gregtech
            ? com.gtnhplanner.machines.game.WebEffect.recipe(node)
            : null;
        final com.gtnhplanner.machines.web.Web.Node before = recipe == null ? null
            : com.gtnhplanner.machines.game.WebCards.node(node, node.machineConfig, recipe);
        useMachine(node, machine, gregtech);
        if (before == null) return;
        final com.gtnhplanner.machines.web.HatchInput.Hatches h = com.gtnhplanner.machines.web.HatchInput
            .carry(recipe, before, com.gtnhplanner.machines.game.WebCards.handlerId(node, recipe));
        if (h == null) return;
        node.machineConfig.setString("voltage", h.tier());
        if (h.amps() > 0) node.machineConfig.setInt("amp", 1);
    }

    /** The card's machine and settings as the website reads them, without the hatches a new card has yet to get. */
    private static com.gtnhplanner.machines.web.Web.Node fresh(final Node node,
        final com.gtnhplanner.machines.web.Web.Recipe recipe) {
        final com.gtnhplanner.machines.web.Web.Node web = com.gtnhplanner.machines.game.WebCards
            .node(node, node.machineConfig, recipe);
        web.hatchVoltageTier = null;
        web.hatchAmps = null;
        web.powerInputMode = null;
        return web;
    }

    /** Smallest tier whose voltage (8 * 4^tier) covers the recipe's EU/t. */
    public static int recipeTier(final long euPerTick) {
        int tier = 0;
        while (tier < TIERS.length - 1 && 8L << (2 * tier) < euPerTick) tier++;
        return tier;
    }

    public static int tierIndex(final String name) {
        for (int i = 0; i < TIERS.length; i++) if (TIERS[i].equalsIgnoreCase(name)) return i;
        return -1;
    }

    private static List<ItemStack> catalysts(final Node node) {
        final RecipeHandlerRef ref = com.gtnhplanner.nei.RecipeRefs.of(node.recipeId);
        final List<ItemStack> out = new java.util.ArrayList<>();
        if (ref != null) for (final PositionedStack s : RecipeCatalysts.getRecipeCatalysts(ref.handler))
            if (s != null && s.item != null) out.add(s.item);
        return out;
    }

    public static ItemStack firstCatalyst(final Node node) {
        final RecipeHandlerRef ref = com.gtnhplanner.nei.RecipeRefs.of(node.recipeId);
        if (ref == null) return null;
        final List<PositionedStack> stacks = RecipeCatalysts.getRecipeCatalysts(ref.handler);
        return stacks.isEmpty() || stacks.get(0) == null ? null : stacks.get(0).item;
    }

    /**
     * Runs the recipe on {@code machine}: GregTech single blocks bring their tier, multiblocks their options; a steam
     * machine has no tier (its voltage is left as it was, and nothing reads it).
     */
    public static void useMachine(final Node node, final ItemStack machine, final boolean gregtech) {
        node.machineName = itemKey(machine);
        followMachine(node);
        // A crafting card on the Auto Workbench is a GregTech card, and a plain one again off it.
        com.gtnhplanner.machines.game.AutoWorkbench.choose(node, machine);
        if (!gregtech && !com.gtnhplanner.machines.game.AutoWorkbench.on(node)) return;
        final GtMachines.Kind kind = GtMachines.of(machine);
        if (kind == null) return;
        node.machineConfig.setBoolean("gt_multiblock", kind.multiblock());
        if (!kind.multiblock() && !kind.steam() && kind.tier() >= 0 && kind.tier() < TIERS.length) {
            node.machineConfig.setString("voltage", TIERS[kind.tier()]);
        }
        if (!kind.multiblock() || !GtceuProvider.isCard(node)) return;
        // A GregTech CEu multiblock has at least one 2 A energy hatch, a tier, and a coil when it takes one.
        if (intSetting(node.machineConfig, "amp") < 2) node.machineConfig.setInt("amp", 2);
        final int ownTier = ownTier(machine);
        if (ownTier >= 0) node.machineConfig.setString("voltage", TIERS[ownTier]);
        else if (tierIndex(stringSetting(node.machineConfig, "voltage")) < 0) {
            final Object eut = node.properties.get(GTKeys.EU_PER_TICK);
            node.machineConfig
                .setString("voltage", TIERS[Math.max(1, recipeTier(eut instanceof final Number n ? n.longValue() : 0))]);
        }
        seedCoil(node);
    }

    /** NTM's, a mod reader's and GregTech CEu's numbers, and their furnaces on a furnace card, follow the card's machine. */
    public static void followMachine(final Node node) {
        if (node.machineConfig.profileId.startsWith(com.gtnhplanner.data.provider.NtmProvider.PREFIX)
            || node.machineName.startsWith("item:hbm:") || GtceuProvider.isCard(node)
            || node.properties.containsKey(com.gtnhplanner.data.provider.mods.ModProvider.READ)
            || node.machineName.startsWith("item:gtceu:")) node.refresh();
    }

    /** "item:modid:name:meta", how a chosen machine is remembered in the node's machine name. */
    public static String itemKey(final ItemStack stack) {
        final Object name = Item.itemRegistry.getNameForObject(stack.getItem());
        return "item:" + name + ":" + stack.meta();
    }

    public static boolean matches(final ItemStack stack, final String key) {
        return stack != null && key != null && key.equals(itemKey(stack));
    }

    /** A setting as the engine reads it: the stored value, or the profile's default when a saved plan left it out. */
    public static Object setting(final MachineConfig cfg, final String key) {
        final Object v = cfg.settings.get(key);
        if (v != null) return v;
        for (final SettingDef<?> def : cfg.getProfile()
            .settings()) {
            if (def.key.equals(key)) return def.defaultValue;
        }
        return null;
    }

    public static int intSetting(final MachineConfig cfg, final String key) {
        return setting(cfg, key) instanceof final Number n ? n.intValue() : 0;
    }

    public static boolean boolSetting(final MachineConfig cfg, final String key) {
        return setting(cfg, key) instanceof final Boolean b && b;
    }

    public static String stringSetting(final MachineConfig cfg, final String key) {
        return setting(cfg, key) instanceof final String s ? s : "";
    }
}
