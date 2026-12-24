package com.gtnhplanner.forge;

import com.mojang.blaze3d.platform.InputConstants;
import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.client.ChatShare;
import com.gtnhplanner.compat.mc.Hud;
import com.gtnhplanner.ui.world.PlannerKeys;
import com.gtnhplanner.ui.world.LinkPicker;
import com.gtnhplanner.compat.mc.WorldPainter;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import com.gtnhplanner.compat.Platform;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

/** The Forge 1.20.1 entry point. Client-only: on a dedicated server it does nothing. */
@Mod(GtnhPlanner.MODID)
public final class ForgeEntry {

    public ForgeEntry() {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        Client.init(FMLJavaModLoadingContext.get().getModEventBus());
    }

    /** Kept in its own class so a server never loads the client classes it names. */
    private static final class Client {
        static void init(IEventBus modBus) {
            GtnhPlanner.open = new KeyMapping(GtnhPlanner.KEY_OPEN, KeyConflictContext.IN_GAME,
                    InputConstants.Type.KEYSYM, InputConstants.KEY_F8, GtnhPlanner.CATEGORY);
            var playing = PlannerKeys.create(GtnhPlanner.CATEGORY);
            playing.forEach(k -> k.setKeyConflictContext(KeyConflictContext.IN_GAME));
            modBus.addListener((RegisterKeyMappingsEvent e) -> {
                e.register(GtnhPlanner.open);
                playing.forEach(e::register);
            });
            MinecraftForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> Hud.render(e.getGuiGraphics()));
            Platform.init(ModList.get()::isLoaded, FMLPaths.CONFIGDIR.get());
            modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(GtnhPlanner::onClientStarted));
            MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
                if (e.phase == TickEvent.Phase.START) GtnhPlanner.onClientTickStart();
                else GtnhPlanner.onClientTick();
            });
            MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> {
                if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) WorldPainter.world(
                        e.getPoseStack().last().pose(), e.getProjectionMatrix(), e.getCamera().getPosition());
            });
            // The picker's own crosshair takes the game's place while a card is being placed.
            MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> {
                if (e.getNewScreen() instanceof PauseScreen && LinkPicker.giveUp()) e.setCanceled(true);
            });
            MinecraftForge.EVENT_BUS.addListener((RenderGuiOverlayEvent.Pre e) -> {
                if (LinkPicker.active() && e.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id()))
                    e.setCanceled(true);
            });
            MinecraftForge.EVENT_BUS.addListener(
                    (ClientChatReceivedEvent.System e) -> e.setMessage(ChatShare.received(e.getMessage())));
            MinecraftForge.EVENT_BUS.addListener((RegisterClientCommandsEvent e) -> e.getDispatcher()
                    .register(ChatShare.<CommandSourceStack>command()));
        }
    }
}
