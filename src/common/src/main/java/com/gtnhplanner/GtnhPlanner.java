package com.gtnhplanner;

import java.util.Objects;

import com.gtnhplanner.compat.Platform;
import com.gtnhplanner.compat.jei.JeiAccess;
import com.gtnhplanner.compat.mc.Minecraft;
import com.gtnhplanner.compat.nei.NEIClientConfig;
import com.gtnhplanner.data.flowchart.Plan;
import com.gtnhplanner.ui.Planner;
import com.mojang.logging.LogUtils;
import net.minecraft.client.KeyMapping;
import org.slf4j.Logger;

/**
 * The shared part of the mod, compiled into every loader's jar. The loader modules create the key, fill in
 * {@link Platform} and call the two hooks below.
 */
public final class GtnhPlanner {

    public static final String MODID = "gtnhplanner";
    public static final Logger LOG = LogUtils.getLogger();

    public static final String KEY_OPEN = "key.neiflowchart.open";
    //#if <=1.21.1
    /** The controls screen section: a translation key before 26.1, a KeyMapping.Category made by the loader after. */
    public static final String CATEGORY = "key.categories.neiflowchart";
    //#endif

    /** Set by the loader module before key registration. */
    public static KeyMapping open;

    /** The world the loaded plans belong to, or null when none is being played. */
    private static String world;

    private GtnhPlanner() {}

    public static void onClientStarted() {
        Config.synchronizeConfiguration(Platform.configDir()
            .resolve("gtnhplanner.properties")
            .toFile());
        if (!Platform.hasViewer()) {
            LOG.warn("GTNH Planner needs JEI or NEI Rewrite to read recipes; it stays off");
            return;
        }
        Compat.init();
        if (Platform.isModLoaded("notenoughitems")) addNeiButton();
        if (Platform.isModLoaded("ftblibrary")) keepFtbButtonsOff();
    }

    private static void addNeiButton() {
        try {
            com.gtnhplanner.compat.jei.NeiPlanButton.register();
        } catch (final LinkageError e) {
            // A NEI Rewrite from before recipe buttons, such as the released 1.4.2.
            LOG.info("This NEI Rewrite has no recipe buttons, so its recipe pages get no plan button");
        }
        try {
            com.gtnhplanner.compat.jei.NeiExtras.register();
        } catch (final LinkageError e) {
            // Released NEI Rewrite 1.4.2 has no calls for these.
            LOG.info("This NEI Rewrite is older than 1.5.0: no planner button on its bar");
        }
    }

    /** FTB Library puts its buttons in the top left of every container screen: over the planner's tabs. */
    private static void keepFtbButtonsOff() {
        try {
            final Class<?> api = Class.forName("dev.ftb.mods.ftblibrary.api.client.FTBLibraryClientApi");
            api.getMethod("addSidebarScreenBlacklist", String[].class)
                .invoke(api.getMethod("get")
                    .invoke(null), (Object) new String[] { com.gtnhplanner.compat.mc.McScreen.class.getName() });
        } catch (final ReflectiveOperationException e) {
            LOG.info("This FTB Library has no way to keep its buttons off the planner");
        }
    }

    private static boolean openRequested;

    /** Opens the planner at the end of this tick, after whatever screen ran the command is done with it. */
    public static void openSoon() {
        openRequested = true;
    }

    /** The plan over the world, its keys first: they are read before anything asks about them. */
    private static void worldTick() {
        com.gtnhplanner.ui.world.PlannerKeys.tick();
        com.gtnhplanner.ui.world.PlacementKeys.tick();
        com.gtnhplanner.ui.world.LinkPicker.tick();
        com.gtnhplanner.ui.world.LinkTarget.tick();
        com.gtnhplanner.ui.world.WorldView.tick();
        com.gtnhplanner.ui.world.PlanOverlay.tick();
        //#if >=26.1.2
        com.gtnhplanner.compat.mc.WorldPainter.tick();
        //#endif
    }

    /** At the start of every client tick, before the game reads the mouse. */
    public static void onClientTickStart() {
        com.gtnhplanner.ui.world.LinkPicker.startTick();
    }

    /** At the end of every client tick. */
    public static void onClientTick() {
        if (!Platform.hasViewer()) {
            sayViewerMissing();
            return;
        }
        // A planner that was closed is told now, before its world's plans are saved and let go.
        com.gtnhplanner.compat.mc.McScreen.checkCovered();
        final String now = net.minecraft.client.Minecraft.getInstance().level == null ? null
            : NEIClientConfig.currentWorld();
        if (!Objects.equals(now, world)) {
            // Saved to the world it came from before the next one is read.
            if (world != null) Plan.unloadPlan();
            com.gtnhplanner.ui.task.TaskPictures.stop();
            world = now;
            NEIClientConfig.setWorld(now);
        }
        worldTick();
        com.gtnhplanner.ui.task.TaskPictures.tick();
        if (openRequested) {
            openRequested = false;
            if (world != null) Planner.open();
        }
        if (open == null) return;
        while (open.consumeClick()) {
            if (world == null || Minecraft.screen() != null) continue;
            openWhenReady();
        }
    }

    /**
     * Opens the planner once the recipes are in. NEI Rewrite reads them in the background and hands them over last;
     * plans read before that would come up with blank cards.
     */
    public static void openWhenReady() {
        if (JeiAccess.runtime() == null) say("Recipes are still loading. Try again in a moment.");
        else Planner.open();
    }

    /** Without a viewer no plan is loaded, so none can be saved over; the key only says why nothing opens. */
    private static void sayViewerMissing() {
        if (open == null) return;
        while (open.consumeClick()) say("GTNH Planner needs JEI or NEI Rewrite.");
    }

    private static void say(final String text) {
        final net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
        if (player != null) player.sendSystemMessage(net.minecraft.network.chat.Component.literal(text));
    }
}
