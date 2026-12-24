package com.gtnhplanner.machines.game;

import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.data.flowchart.Node;
import java.util.List;
import javax.annotation.Nullable;

/** GT++'s Auto Workbench; GregTech is not read in this version. */
public final class AutoWorkbench {

    private AutoWorkbench() {}

    public static List<ItemStack> stacks() {
        return List.of();
    }

    public static boolean is(@Nullable final ItemStack machine) {
        return false;
    }

    public static boolean crafts(@Nullable final Node node) {
        return false;
    }

    public static boolean on(@Nullable final Node node) {
        return false;
    }

    public static void choose(final Node node, final ItemStack machine) {}

    public static boolean crafts(final com.gtnhplanner.compat.nei.IRecipeHandler handler) {
        return false;
    }
}
