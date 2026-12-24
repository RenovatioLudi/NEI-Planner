package com.gtnhplanner.machines.game;

import com.gtnhplanner.data.MachineConfig;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.machines.web.NodeMath;
import com.gtnhplanner.machines.web.Web;
import javax.annotation.Nullable;

/** GregTech cards run on the website's maths (machines/web); reading a card for it comes with GregTech support. */
public final class WebEffect {

    private WebEffect() {}

    @Nullable
    public static NodeMath.Result result(final Node node, final MachineConfig cfg) {
        return null;
    }

    @Nullable
    public static Web.Recipe recipe(final Node node) {
        return null;
    }
}
