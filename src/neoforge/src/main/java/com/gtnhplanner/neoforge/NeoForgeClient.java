package com.gtnhplanner.neoforge;

import com.mojang.blaze3d.platform.InputConstants;
import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.client.ChatShare;
import com.gtnhplanner.compat.mc.Hud;
import com.gtnhplanner.ui.world.PlannerKeys;
import com.gtnhplanner.ui.world.LinkPicker;
// NeoForge renamed the HUD's events and layers from Gui to Hud names in 26.4.0.6-beta.
//#if >=26.4
import net.neoforged.neoforge.client.event.RenderHudEvent;
import net.neoforged.neoforge.client.event.RenderHudLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
//#else
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
//#endif
import com.gtnhplanner.compat.mc.WorldPainter;
//#if <=1.21.1
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
//#else
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
//#endif
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.commands.CommandSourceStack;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import com.gtnhplanner.compat.Platform;
import net.minecraft.client.KeyMapping;
//#if >=26.1.2
import net.minecraft.resources.Identifier;
//#endif
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;

/** The NeoForge entry point: a client-only mod (it does nothing on a dedicated server). */
@Mod(value = GtnhPlanner.MODID, dist = Dist.CLIENT)
public final class NeoForgeClient {

    //#if <=1.21.1
    private static final String CATEGORY = GtnhPlanner.CATEGORY;
    //#else
    private static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(GtnhPlanner.MODID, "main"));
    //#endif

    public NeoForgeClient(IEventBus modBus) {
        //#if <=26.2
        GtnhPlanner.open = new KeyMapping(GtnhPlanner.KEY_OPEN, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, InputConstants.KEY_F8, CATEGORY);
        //#else
        GtnhPlanner.open = new KeyMapping(GtnhPlanner.KEY_OPEN, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYBOARD, InputConstants.KEY_F8, CATEGORY);
        //#endif

        var playing = PlannerKeys.create(CATEGORY);
        playing.forEach(k -> k.setKeyConflictContext(KeyConflictContext.IN_GAME));
        //#if <=1.21.1
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(GtnhPlanner.open);
            playing.forEach(e::register);
        });
        //#else
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.registerCategory(CATEGORY);
            e.register(GtnhPlanner.open);
            playing.forEach(e::register);
        });
        //#endif
        //#if >=26.4
        NeoForge.EVENT_BUS.addListener((RenderHudEvent.Post e) -> Hud.render(e.getGuiGraphics()));
        //#else
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> Hud.render(e.getGuiGraphics()));
        //#endif
        Platform.init(ModList.get()::isLoaded, FMLPaths.CONFIGDIR.get());
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(GtnhPlanner::onClientStarted));
        // The picker's own crosshair takes the game's place while a card is being placed.
        //#if >=26.4
        NeoForge.EVENT_BUS.addListener((RenderHudLayerEvent.Pre e) -> {
            if (LinkPicker.active() && e.getName().equals(VanillaHudLayers.CROSSHAIR)) e.setCanceled(true);
        });
        //#else
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre e) -> {
            if (LinkPicker.active() && e.getName().equals(VanillaGuiLayers.CROSSHAIR)) e.setCanceled(true);
        });
        //#endif
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre e) -> GtnhPlanner.onClientTickStart());
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> {
            if (e.getNewScreen() instanceof PauseScreen && LinkPicker.giveUp()) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> GtnhPlanner.onClientTick());
        //#if <=1.21.1
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> {
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES)
                WorldPainter.world(e.getModelViewMatrix(), e.getProjectionMatrix(), e.getCamera().getPosition());
        });
        //#else
        NeoForge.EVENT_BUS.addListener((SubmitCustomGeometryEvent e) -> WorldPainter.submit(e.getSubmitNodeCollector(),
            e.getPoseStack(), e.getLevelRenderState().cameraRenderState));
        //#endif
        NeoForge.EVENT_BUS.addListener(
                (ClientChatReceivedEvent.System e) -> e.setMessage(ChatShare.received(e.getMessage())));
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent e) -> e.getDispatcher()
                .register(ChatShare.<CommandSourceStack>command()));
    }
}
