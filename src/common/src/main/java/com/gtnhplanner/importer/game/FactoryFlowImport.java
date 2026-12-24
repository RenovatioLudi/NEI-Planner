package com.gtnhplanner.importer.game;

import com.gtnhplanner.api.PlanAPI;
import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.data.flowchart.Graph;
import com.gtnhplanner.data.flowchart.Plan;
import com.gtnhplanner.importer.FfConverter;

/** The game side of reading a plan in; website plan links and codes are read in a later version. */
public final class FactoryFlowImport {

    private FactoryFlowImport() {}

    public static FfConverter.Result importAsSlot(final String text) {
        // Text that is no plan at all fails here, as it did in the original.
        com.gtnhplanner.importer.FfImport.read(text);
        throw new UnsupportedOperationException("Website plans are not read in this version yet");
    }

    public static String idOf(final ItemStack stack) {
        return GameIds.itemId(stack);
    }

    public static String idOf(final FluidStack fluid) {
        return GameIds.fluidId(fluid);
    }

    /** Adds a graph as a new plan slot (its name made unique among the slots), switches to it and saves. */
    public static void addAsSlot(final Graph graph) {
        final Plan plan = Plan.getInstance();
        final String base = graph.getName() == null || graph.getName()
            .isBlank() ? "Imported plan"
                : graph.getName()
                    .trim();
        String name = base;
        for (int n = 2; taken(plan, name); n++) name = base + " " + n;
        graph.setName(name);
        plan.getGraphs()
            .add(graph);
        plan.setActiveIndex(
            plan.getGraphs()
                .size() - 1);
        PlanAPI.save();
    }

    private static boolean taken(final Plan plan, final String name) {
        for (final Graph g : plan.getGraphs()) if (name.equals(g.getName())) return true;
        return false;
    }
}
