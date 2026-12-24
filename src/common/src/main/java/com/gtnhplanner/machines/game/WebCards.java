package com.gtnhplanner.machines.game;

import com.gtnhplanner.data.MachineConfig;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.machines.web.Web;
import javax.annotation.Nullable;

/** GregTech cards run on the website's maths (machines/web); reading a card for it comes with GregTech support. */
public final class WebCards {

    private WebCards() {}

    public static final String VOLTAGE = "voltage", AMPS = "amp", HATCH_TYPE = "energy_hatch_type", COIL = "coil";

    @Nullable
    public static String mapId(final Node node) {
        return null;
    }

    @Nullable
    public static Web.Node node(final Node node, final MachineConfig cfg, final Web.Recipe recipe) {
        return null;
    }

    @Nullable
    public static String handlerId(final Node node, final Web.Recipe recipe) {
        return null;
    }
}
