package com.gtnhplanner.fabric.mixin;

import com.gtnhplanner.ui.world.LinkPicker;
//#if >=26.2
import net.minecraft.client.gui.Gui;
//#else
import net.minecraft.client.Minecraft;
//#endif
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets Escape cancel the active {@link LinkPicker} instead of opening the pause menu. */
//#if >=26.2
@Mixin(Gui.class)
//#else
@Mixin(Minecraft.class)
//#endif
public abstract class MinecraftMixin {

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void neiplanner$cancelPauseWhilePicking(final Screen screen, final CallbackInfo ci) {
        if (screen instanceof PauseScreen && LinkPicker.giveUp()) ci.cancel();
    }
}
