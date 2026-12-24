package com.gtnhplanner.machines.game;

import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.machines.FormulaLine;
import java.util.List;
import javax.annotation.Nullable;

/** GregTech's Tree Growth Simulator and Bacterial Vat on a card; GregTech is not read in this version. */
public final class MachineModels {

    private MachineModels() {}

    public record Option(String key, String label, @Nullable ItemStack icon) {}

    public record Setting(String key, String label, String value, @Nullable ItemStack icon, List<Option> options,
        boolean number, double min, double max, double step, boolean warn) {}

    public static boolean isModelled(final Node node) {
        return false;
    }

    public static List<FormulaLine> formulas(final Node node) {
        return List.of();
    }

    public static List<Setting> settings(final Node node) {
        return List.of();
    }

    public static List<FormulaLine> formulas(final Node node, final double machines) {
        return List.of();
    }
}
