package com.gtnhplanner.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.client.ChatShare;
import com.gtnhplanner.compat.mc.Hud;
import com.gtnhplanner.ui.world.PlannerKeys;
import com.gtnhplanner.compat.mc.WorldPainter;
//#if <=1.21.1
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
//#else
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import com.gtnhplanner.ui.world.LinkPicker;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
//#endif
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import com.gtnhplanner.compat.Platform;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//#if <=1.21.1
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
//#else
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.resources.Identifier;
//#endif
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
//#if >=26.4
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#endif

/** The Fabric entry point (fabric.mod.json, "client"). */
public final class FabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        Platform.init(FabricLoader.getInstance()::isModLoaded, FabricLoader.getInstance().getConfigDir());
        //#if <=1.21.1
        GtnhPlanner.open = KeyBindingHelper.registerKeyBinding(new KeyMapping(GtnhPlanner.KEY_OPEN,
                InputConstants.Type.KEYSYM, InputConstants.KEY_F8, GtnhPlanner.CATEGORY));
        PlannerKeys.create(GtnhPlanner.CATEGORY).forEach(KeyBindingHelper::registerKeyBinding);
        HudRenderCallback.EVENT.register((g, delta) -> Hud.render(g));
        //#elif <=26.2
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(GtnhPlanner.MODID, "main"));
        GtnhPlanner.open = KeyMappingHelper.registerKeyMapping(new KeyMapping(GtnhPlanner.KEY_OPEN,
                InputConstants.Type.KEYSYM, InputConstants.KEY_F8, category));
        //#else
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(GtnhPlanner.MODID, "main"));
        GtnhPlanner.open = KeyMappingHelper.registerKeyMapping(new KeyMapping(GtnhPlanner.KEY_OPEN,
                InputConstants.Type.KEYBOARD, InputConstants.KEY_F8, category));
        //#endif
        //#if >1.21.1
        PlannerKeys.create(category).forEach(KeyMappingHelper::registerKeyMapping);
        //#endif
        // The picker's own crosshair takes the game's place while a card is being placed (from 26.1, where Fabric can).
        //#if >=26.4
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> new HudElement() {
            @Override
            public void update(DeltaTracker delta) {
                original.update(delta);
            }

            @Override
            public void extractRenderState(GuiGraphicsExtractor g) {
                if (!LinkPicker.active()) original.extractRenderState(g);
            }
        });
        //#elif >=26.1.2
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (g, delta) -> {
            if (!LinkPicker.active()) original.extractRenderState(g, delta);
        });
        //#endif
        //#if >=26.4
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GtnhPlanner.MODID, "hud"), g -> Hud.render(g));
        //#elif >=26.1.2
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GtnhPlanner.MODID, "hud"),
                (g, delta) -> Hud.render(g));
        //#endif

        ClientTickEvents.START_CLIENT_TICK.register(mc -> GtnhPlanner.onClientTickStart());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> GtnhPlanner.onClientTick());
        //#if <=1.20.1
        WorldRenderEvents.LAST.register(context -> WorldPainter.world(context.matrixStack().last().pose(),
                context.projectionMatrix(), context.camera().getPosition()));
        //#elif <=1.21.1
        WorldRenderEvents.LAST.register(context -> WorldPainter.world(context.positionMatrix(),
                context.projectionMatrix(), context.camera().getPosition()));
        //#else
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> WorldPainter.submit(context.submitNodeCollector(),
            context.poseStack(), context.levelState().cameraRenderState));
        //#endif
        ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) -> ChatShare.received(message));
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, registry) -> dispatcher.register(ChatShare.<FabricClientCommandSource>command()));
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> GtnhPlanner.onClientStarted());
    }
}
