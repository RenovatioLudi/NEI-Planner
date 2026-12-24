package com.gtnhplanner.machines.game;

import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.machines.Bees;
import java.util.List;
import javax.annotation.Nullable;

/** Forestry's bee cards; the mod is not on these versions in that form. */
public final class BeeCards {

    private BeeCards() {}

    public static boolean isBee(final Node node) {
        return false;
    }

    public static String cardName(final Node node) {
        return node.machineName;
    }

    public static List<ItemStack> housingChoices() {
        return List.of();
    }

    @Nullable
    public static Bees.Housing housingOf(@Nullable final ItemStack machine) {
        return null;
    }

    @Nullable
    public static ItemStack housingStack(final Bees.Housing housing) {
        return null;
    }

    public static boolean remembered(final String key) {
        return false;
    }

    @Nullable
    public static Bees.Setup setup(final Node node) {
        return null;
    }
}
