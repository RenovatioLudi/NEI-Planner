package com.gtnhplanner.ui;

import com.gtnhplanner.compat.mc.Item;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.FluidRegistry;
import com.gtnhplanner.compat.mc.FluidStack;

import org.jetbrains.annotations.Nullable;

import com.gtnhplanner.data.flowchart.Port;
import com.gtnhplanner.ui.card.CardDefaults;

/**
 * The resource a drawer holds, as the key saved with it: {@code item:<registry name>:<meta>} or {@code fluid:<name>}.
 * The engine treats the key as opaque; the board uses it to draw the drawer and to match ports to drawers.
 */
public final class Resources {

    private Resources() {}

    /** The key of what flows through a port, or "" when the port holds something else. */
    public static String key(final Port<?> port) {
        final Object value = port.getValue();
        if (value instanceof final FluidStack fluid && fluid.getFluid() != null) return "fluid:" + fluid.getFluid()
            .getName();
        if (value instanceof final ItemStack stack && stack.getItem() != null) return CardDefaults.itemKey(stack);
        if (value instanceof final com.gtnhplanner.power.Energy energy) return energy.key();
        return "";
    }

    /** The key of a stack as NEI shows it; fluid display items (GT's fluid cells in NEI) become the fluid. */
    public static String keyOf(final ItemStack stack) {
        final FluidStack fluid = com.gtnhplanner.compat.nei.StackInfo.getFluid(stack);
        if (fluid != null && fluid.getFluid() != null) return "fluid:" + fluid.getFluid()
            .getName();
        return CardDefaults.itemKey(stack);
    }

    /** Energy of any unit (a generator's output, a craft's mana): drawn as a bolt. */
    public static boolean isPower(final String key) {
        return com.gtnhplanner.power.Energy.Unit.of(key) != null;
    }

    /**
     * EU, HE, FE or SU: read a tick, and only drawers take it. Mana, source and flux are not: a port of theirs is wired,
     * pinned and left open as an item's is.
     */
    public static boolean isDraw(final String key) {
        final com.gtnhplanner.power.Energy.Unit unit = com.gtnhplanner.power.Energy.Unit.of(key);
        return unit != null && !unit.amount();
    }

    public static boolean isFluid(final String key) {
        return key.startsWith("fluid:");
    }

    @Nullable
    public static FluidStack fluid(final String key) {
        if (!isFluid(key)) return null;
        return FluidRegistry.getFluidStack(key.substring("fluid:".length()), 1000);
    }

    /**
     * The stack NEI should see for a resource (R, U, bookmarks): the item itself, or for a fluid GregTech's display
     * item, as NEI shows fluids; null when there is none.
     */
    @Nullable
    public static ItemStack lookupStack(@Nullable final ItemStack item, @Nullable final FluidStack fluid) {
        if (item != null) return item.copy();
        return fluid == null ? null : ItemStack.display(fluid);
    }

    @Nullable
    public static ItemStack item(final String key) {
        if (!key.startsWith("item:")) return null;
        final int lastColon = key.lastIndexOf(':');
        if (lastColon <= "item:".length()) return null;
        final Object item = Item.itemRegistry.getObject(key.substring("item:".length(), lastColon));
        if (!(item instanceof final Item found)) return null;
        String tail = key.substring(lastColon + 1);
        // A potion's key ends "damage~potion".
        final int tilde = tail.indexOf('~');
        final String variant = tilde < 0 ? "" : tail.substring(tilde + 1);
        if (tilde >= 0) tail = tail.substring(0, tilde);
        int meta = 0;
        try {
            meta = Integer.parseInt(tail);
        } catch (final NumberFormatException ignored) {}
        final ItemStack stack = new ItemStack(found, 1, meta);
        if (!variant.isEmpty()) stack.setVariant(variant);
        return stack;
    }

    /** The resource's display name, for drawers saved without a label. */
    public static String name(final String key) {
        final com.gtnhplanner.power.Energy.Unit energy = com.gtnhplanner.power.Energy.Unit.of(key);
        if (energy != null) return energy.title();
        final FluidStack fluid = fluid(key);
        if (fluid != null) return fluid.getLocalizedName();
        final ItemStack item = item(key);
        if (item != null) {
            try {
                return item.getDisplayName();
            } catch (final RuntimeException e) {
                return key;
            }
        }
        return key;
    }

    /** A plan's face: its own icon, else the first thing it makes into a drawer, else what its cards make. */
    @javax.annotation.Nullable
    public static String faceKey(final com.gtnhplanner.data.flowchart.Graph g) {
        if (g.getIcon() != null) return g.getIcon();
        for (final com.gtnhplanner.data.flowchart.Drawer d : g.getDrawers()) {
            if (d.getKind() == com.gtnhplanner.data.flowchart.Drawer.Kind.PRODUCT) return d.getResourceKey();
        }
        for (final com.gtnhplanner.data.flowchart.Node n : g.getNodes()) {
            for (final Port<?> p : n.outputs) {
                final String k = key(p);
                if (!k.isEmpty() && !isPower(k)) return k;
            }
        }
        return null;
    }
}
