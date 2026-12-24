package com.gtnhplanner.machines.game;

import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.data.MachineConfig;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.machines.web.NodeMath;
import javax.annotation.Nullable;

/** GregTech cards run on the website's maths (machines/web); reading a card for it comes with GregTech support. */
public final class WebSettings {

    private WebSettings() {}

    public static final String COIL = WebCards.COIL, HATCH_TYPE = WebCards.HATCH_TYPE;

    public record Coil(String key, String label, int heat, int recipeHeat, @Nullable ItemStack icon) {}

    public static boolean isKey(final String key) {
        return false;
    }

    @Nullable
    public static Coil coil(final Node node, final MachineConfig cfg, final NodeMath.Result result) {
        return null;
    }
}
