package com.gtnhplanner.compat.mc;

import java.awt.image.BufferedImage;

import com.mojang.blaze3d.platform.NativeImage;

/** The bound texture that {@link Tessellator} draws, and textures made in memory. */
public final class TextureManager {

    private ResourceLocation bound;

    TextureManager() {}

    public void bindTexture(final ResourceLocation location) {
        bound = location;
    }

    public ResourceLocation bound() {
        return bound;
    }

    public void loadTexture(final ResourceLocation location, final AbstractTexture texture) {
        texture.loadTexture(null);
        final BufferedImage image = TextureUtil.UPLOADS.remove(texture.getGlTextureId());
        if (image == null) return;
        final NativeImage out = new NativeImage(image.getWidth(), image.getHeight(), false);
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            final int argb = image.getRGB(x, y);
            //#if >=26.1.2
            out.setPixel(x, y, argb);
            //#else
            out.setPixelRGBA(x, y, argb & 0xFF00FF00 | (argb & 0xFF0000) >> 16 | (argb & 0xFF) << 16);
            //#endif
        }
        //#if >=26.4
        final var made = new net.minecraft.client.renderer.texture.ExternalTextureProvider(
            net.minecraft.client.renderer.texture.TextureResources.from2dImage(location::toString, out));
        out.close();
        net.minecraft.client.Minecraft.getInstance()
            .getTextureManager()
            .registerProvider(location.id(), made);
        //#elif >=26.1.2
        net.minecraft.client.Minecraft.getInstance()
            .getTextureManager()
            .register(location.id(), new net.minecraft.client.renderer.texture.DynamicTexture(location::toString, out));
        //#else
        net.minecraft.client.Minecraft.getInstance()
            .getTextureManager()
            .register(location.id(), new net.minecraft.client.renderer.texture.DynamicTexture(out));
        //#endif
    }

    public void deleteTexture(final ResourceLocation location) {
        net.minecraft.client.Minecraft.getInstance()
            .getTextureManager()
            .release(location.id());
    }
}
