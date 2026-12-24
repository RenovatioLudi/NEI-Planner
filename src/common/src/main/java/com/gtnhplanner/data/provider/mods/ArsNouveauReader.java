package com.gtnhplanner.data.provider.mods;

import java.util.List;
import java.util.Optional;

import com.gtnhplanner.api.RecipePropertyAPI;
import com.gtnhplanner.compat.jei.ModRecipeHandler;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.data.MachineProfileRegistry;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.flowchart.Port;
import com.gtnhplanner.power.Energy;

/**
 * Ars Nouveau (1.20.1 and 1.21.1): Source per craft, the machines' times, the pedestal items a craft keeps and the
 * output chances. No machine of its has upgrades or tiers.
 */
public final class ArsNouveauReader extends ModReader {

    private static final Energy.Unit SOURCE = Energy.Unit.SOURCE;

    /** EnchantingApparatusTile ends a craft when its counter reaches 210, on 1.20.1 when it passes it. */
    //#if >=1.21.1
    private static final int APPARATUS_TICKS = 210;
    //#else
    private static final int APPARATUS_TICKS = 211;
    //#endif

    //#if 1.21.1
    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> KEPT = net.minecraft.tags.TagKey
        .create(
            net.minecraft.core.registries.Registries.ITEM,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ars_nouveau", "apparatus_not_consumed"));
    //#endif

    /** The kinds of machine, each with its categories (1.20.1 and 1.21.1 name two of them differently). */
    private enum Kind {

        IMBUEMENT("Imbuement Chamber", "imbuement"),
        APPARATUS("Enchanting Apparatus", "enchanting_apparatus", "enchantment_apparatus", "enchantment",
            "armor_upgrade"),
        SCRIBES("Scribe's Table", "glyph_recipe", "glyph"),
        CRUSH("Glyph of Crush", "crush"),
        BUDDING("Amethyst Golem", "budding_conversion"),
        ALAKARKINOS("Alakarkinos", "alakarkinos_conversion"),
        SCRYING("Ritual of Scrying", "scry_ritual");

        private final String title;
        private final List<String> paths;

        Kind(final String title, final String... paths) {
            this.title = title;
            this.paths = List.of(paths);
        }

        private String profile() {
            return "ars:" + paths.get(0);
        }

        private static Kind of(final String uid) {
            if (!uid.startsWith("ars_nouveau:")) return null;
            final String path = uid.substring("ars_nouveau:".length());
            for (final Kind kind : values()) if (kind.paths.contains(path)) return kind;
            return null;
        }
    }

    @Override
    public boolean takes(final String uid) {
        return Kind.of(uid) != null;
    }

    @Override
    public void register() {
        for (final Kind kind : Kind.values())
            MachineProfileRegistry.register(profile(kind.profile(), kind.title, SOURCE).build());
    }

    @Override
    public Numbers read(final Node node, final ModRecipeHandler<?> page, final int number) {
        final Kind kind = Kind.of(page.uid());
        final Object recipe = page.raw(number);
        int ticks = 0;
        double source = 0;
        switch (kind) {
            case IMBUEMENT -> {
                source = Reflect.number(recipe, "source", 0);
                centreOnly(node.inputs);
                // At least 100 ticks, while it draws up to 200 Source from the jars every 20.
                ticks = Math.max(100, 20 * (int) Math.ceil(source / 200));
                // Under 200 it takes only the cost from the jars but gains 200, and the rest pays for later crafts.
                if (source < 200) source *= source / 200;
            }
            case APPARATUS -> {
                source = Reflect.number(recipe, "sourceCost", 0);
                pedestals(node);
                ticks = APPARATUS_TICKS;
            }
            // It takes one item every 20 ticks from the inventories near it, then works for 120. The XP the
            // player pays has no resource on the card.
            case SCRIBES -> ticks = 120
                + (Reflect.get(recipe, "inputs") instanceof final List<?> inputs ? 20 * inputs.size() : 0);
            // A spell: no time of its own.
            case CRUSH -> crush(node.outputs, recipe);
            // The golem's cooldown between two blocks.
            case BUDDING -> ticks = 6000;
            case ALAKARKINOS -> {
                alakarkinos(node.outputs, recipe);
                source = alakarkinosSource();
                // Its cooldown of 1200 and three waits of 60; the walk between blocks adds to it.
                ticks = 1380;
            }
            // The page's output is what the ritual highlights: nothing is made.
            case SCRYING -> node.outputs.clear();
        }
        if (source > 0) node.inputs.add(energy(source, SOURCE));
        return new Numbers(kind.profile(), ticks, 0, 0, SOURCE);
    }

    /** The chamber uses up its centre item, the page's first; the pedestals' items stay. */
    private static void centreOnly(final List<Port<?>> inputs) {
        final boolean[] centre = { false };
        inputs.removeIf(port -> {
            if (!(port.getValue() instanceof ItemStack)) return false;
            final boolean pedestal = centre[0];
            centre[0] = true;
            return pedestal;
        });
    }

    /**
     * The apparatus uses up its pedestal items (the page's after the first) and leaves a bucket's or bottle's empty
     * behind; on 1.21.1 the items tagged apparatus_not_consumed stay.
     */
    private static void pedestals(final Node node) {
        boolean centre = true;
        for (final var each = node.inputs.iterator(); each.hasNext();) {
            if (!(each.next()
                .getValue() instanceof final ItemStack stack)) continue;
            if (centre) {
                centre = false;
                continue;
            }
            //#if 1.21.1
            if (stack.vanilla()
                .is(KEPT)) {
                each.remove();
                continue;
            }
            //#endif
            //#if <=1.21.1
            final net.minecraft.world.item.Item left = stack.getItem()
                .vanilla()
                .getCraftingRemainingItem();
            if (left != null) node.outputs.add(
                new Port<>(
                    RecipePropertyAPI.ITEM,
                    ItemStack.of(new net.minecraft.world.item.ItemStack(left), stack.stackSize),
                    1f));
            //#endif
        }
    }

    /** Each output has a chance, and with a max range over 1 it is given 1 to that many times. */
    private static void crush(final List<Port<?>> outputs, final Object recipe) {
        if (!(Reflect.get(recipe, "outputs") instanceof final List<?> list)) return;
        int at = 0;
        for (final Object output : list) {
            if (!(Reflect.get(output, "stack") instanceof final net.minecraft.world.item.ItemStack stack)
                || stack.isEmpty()) continue;
            at = nextItem(outputs, at);
            if (at >= outputs.size()) return;
            final Port<?> port = outputs.get(at++);
            port.setChance((float) Reflect.number(output, "chance", 1));
            final double range = Reflect.number(output, "maxRange", 1);
            if (range > 1) port.setExactAmount(port.getAmount() * (range + 1) / 2);
        }
    }

    /**
     * A converted block rolls one of its tables, picked by the recipes' weights. The page's item chances are shares
     * of the table's drops, which are the chances themselves when a roll gives one item, as the vanilla
     * archaeology tables do.
     */
    private static void alakarkinos(final List<Port<?>> outputs, final Object recipe) {
        if (!(Reflect.get(recipe, "drops") instanceof final Optional<?> found) || found.isEmpty()) return;
        final Object drops = found.get();
        final double weights = Reflect.number(drops, "weight", 0);
        if (weights <= 0 || !(Reflect.get(drops, "list") instanceof final List<?> list)) return;
        final double table = Reflect.number(recipe, "weight", 0) / weights;
        int at = 0;
        for (final Object drop : list) {
            if (!(Reflect.get(drop, "item") instanceof final net.minecraft.world.item.ItemStack stack)
                || stack.isEmpty()) continue;
            at = nextItem(outputs, at);
            if (at >= outputs.size()) return;
            outputs.get(at++)
                .setChance((float) (table * Reflect.number(drop, "chance", 0)));
        }
    }

    /** The first item port from {@code from} on; the list's size when there is none. */
    private static int nextItem(final List<Port<?>> ports, final int from) {
        int at = from;
        while (at < ports.size() && !(ports.get(at)
            .getValue() instanceof ItemStack)) at++;
        return at;
    }

    /** The config's alakarkinosSourceCost, 1000 by default. */
    private static double alakarkinosSource() {
        try {
            final Object value = Class
                .forName(
                    "com.hollingsworth.arsnouveau.setup.config.Config",
                    false,
                    ArsNouveauReader.class.getClassLoader())
                .getField("ALAKARKINOS_SOURCE_COST")
                .get(null);
            return Reflect.number(value, "get", 1000);
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            return 1000;
        }
    }
}
