package com.gtnhplanner.compat.mc;

//#if >=26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif

import com.gtnhplanner.compat.gl.Gfx;
import com.gtnhplanner.ui.world.Minimap;
import com.gtnhplanner.ui.world.PinList;
import com.gtnhplanner.ui.world.PlanOverlay;
import com.gtnhplanner.ui.world.LinkPicker;
import com.gtnhplanner.ui.world.PlacementKeys;
import com.gtnhplanner.ui.world.WorldView;

/**
 * What the planner draws over the game while playing: the plan over the world, the minimap, the pin list, the keys
 * strip, placing and notes. Hidden with any screen open and with the HUD hidden; the minimap and pin list also with
 * the debug screen up, as in 1.7.10. Each loader's HUD event comes here.
 */
public final class Hud {

    private Hud() {}

    //#if >=26.1.2
    public static void render(final GuiGraphicsExtractor g) {
    //#else
    public static void render(final GuiGraphics g) {
    //#endif
        final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null || Minecraft.screen() != null || hidden(mc)) return;
        Gfx.begin(g);
        try {
            // The plan over the world first: the minimap and the pin list go over its cards.
            PlanOverlay.render();
            // These two make way for the debug screen; the rest stays, as in 1.7.10.
            if (debugOpen(mc)) PinList.hidden();
            else {
                Minimap.INSTANCE.draw(g.guiWidth(), g.guiHeight());
                PinList.draw(g.guiWidth(), g.guiHeight());
            }
            PlacementKeys.render();
            LinkPicker.render();
            WorldView.render();
        } finally {
            Gfx.end();
        }
        //#if <=1.21.1
        g.flush();
        //#endif
    }

    private static boolean hidden(final net.minecraft.client.Minecraft mc) {
        //#if <=26.1.2
        return mc.options.hideGui;
        //#else
        return mc.gui.hud.isHidden();
        //#endif
    }

    private static boolean debugOpen(final net.minecraft.client.Minecraft mc) {
        //#if <=1.20.1
        return mc.options.renderDebug;
        //#elif <=1.21.1
        return mc.getDebugOverlay().showDebugScreen();
        //#else
        // Not showDebugScreen(): that is also true while any F3 line is set to always show, such as hitboxes (F3+B).
        return mc.debugEntries.isOverlayVisible();
        //#endif
    }
}
