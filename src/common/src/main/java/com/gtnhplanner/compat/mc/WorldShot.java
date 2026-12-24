package com.gtnhplanner.compat.mc;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.function.Consumer;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/** The game's picture as it stands on the window, and its HUD hidden or not (F1). */
public final class WorldShot {

    private WorldShot() {}

    /**
     * Reads the frame last drawn, at the window's size. Before 26.1 the picture is handed over at once; from 26.1 once
     * the graphics card has given it back.
     */
    public static void read(final Consumer<BufferedImage> taker) {
        //#if <=26.1.2
        final RenderTarget main = Minecraft.getInstance()
            .getMainRenderTarget();
        //#else
        final RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        //#endif
        //#if <=1.21.1
        try (NativeImage image = Screenshot.takeScreenshot(main)) {
            taker.accept(picture(image));
        }
        //#else
        Screenshot.takeScreenshot(main, image -> {
            try (image) {
                taker.accept(picture(image));
            }
        });
        //#endif
    }

    private static BufferedImage picture(final NativeImage image) {
        final int w = image.getWidth(), h = image.getHeight();
        final BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        final int[] pixels = ((DataBufferInt) out.getRaster()
            .getDataBuffer()).getData();
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            //#if <=1.21.1
            final int abgr = image.getPixelRGBA(x, y);
            pixels[y * w + x] = (abgr & 0xFF) << 16 | abgr & 0xFF00 | abgr >> 16 & 0xFF;
            //#else
            pixels[y * w + x] = image.getPixel(x, y) & 0xFFFFFF;
            //#endif
        }
        return out;
    }

    public static boolean hudHidden() {
        //#if <=26.1.2
        return Minecraft.getInstance().options.hideGui;
        //#else
        return Minecraft.getInstance().gui.hud.isHidden();
        //#endif
    }

    public static void hideHud(final boolean hidden) {
        //#if <=26.1.2
        Minecraft.getInstance().options.hideGui = hidden;
        //#else
        if (hudHidden() != hidden) Minecraft.getInstance().gui.hud.toggle();
        //#endif
    }
}
