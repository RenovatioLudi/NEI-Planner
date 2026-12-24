package com.gtnhplanner.compat.mc;

import java.io.IOException;
import java.io.InputStream;

import com.mojang.blaze3d.platform.NativeImage;

//#if >=26.1.2
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
//#endif

/** The pixels of the picture an item is drawn from. */
public final class Sprites {

    private Sprites() {}

    public record Pixels(int[] argb, int width, int height) {}

    /**
     * What casts an item's shadow: a block's cube, else its flat sprite's first frame, which ends at {@code v1} down
     * the texture.
     */
    public record Shadow(boolean cube, ResourceLocation texture, float v1) {}

    /** The item's shadow, or null when its sprite cannot be read. */
    public static Shadow shadow(final ItemStack stack) {
        final Model model = model(stack);
        if (model == null) return null;
        if (model.block()) return new Shadow(true, null, 1);
        final var path = model.texture();
        final var resource = net.minecraft.client.Minecraft.getInstance()
            .getResourceManager()
            .getResource(path);
        if (resource.isEmpty()) return null;
        try (InputStream in = resource.get()
            .open(); NativeImage image = NativeImage.read(in)) {
            final float v1 = Math.min(1, (float) image.getWidth() / image.getHeight());
            return new Shadow(false, new ResourceLocation(path.getNamespace(), path.getPath()), v1);
        } catch (final IOException e) {
            return null;
        }
    }

    //#if >=26.1.2
    private record Model(boolean block, net.minecraft.resources.Identifier texture) {}
    //#else
    private record Model(boolean block, net.minecraft.resources.ResourceLocation texture) {}
    //#endif

    /** How the game draws the item in a slot: whether lit as a block, and its main sprite's texture. */
    private static Model model(final ItemStack stack) {
        final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        //#if >=26.1.2
        final ItemStackRenderState state = new ItemStackRenderState();
        mc.getItemModelResolver()
            .updateForTopItem(state, stack.vanilla(), ItemDisplayContext.GUI, mc.level, null, 0);
        final var material = state.pickParticleMaterial(RandomSource.create(0));
        if (material == null) return null;
        final boolean block = state.usesBlockLight();
        final var name = material.sprite()
            .contents()
            .name();
        //#else
        final var baked = mc.getItemRenderer()
            .getModel(stack.vanilla(), mc.level, null, 0);
        final boolean block = baked.usesBlockLight();
        final var name = baked.getParticleIcon()
            .contents()
            .name();
        //#endif
        return new Model(block, name.withPath("textures/" + name.getPath() + ".png"));
    }

    /** The first frame of the item's main sprite, or null when it cannot be read. */
    public static Pixels of(final ItemStack stack) {
        final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        final Model model = model(stack);
        if (model == null) return null;
        final var resource = mc.getResourceManager()
            .getResource(model.texture());
        if (resource.isEmpty()) return null;
        try (InputStream in = resource.get()
            .open(); NativeImage image = NativeImage.read(in)) {
            final int width = image.getWidth();
            // Animated sprites are vertical strips; the first frame only.
            final int height = Math.min(image.getHeight(), width);
            final int[] argb = new int[width * height];
            for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
                //#if >=26.1.2
                argb[y * width + x] = image.getPixel(x, y);
                //#else
                final int abgr = image.getPixelRGBA(x, y);
                argb[y * width + x] = abgr & 0xFF00FF00 | (abgr & 0xFF) << 16 | (abgr >> 16) & 0xFF;
                //#endif
            }
            return new Pixels(argb, width, height);
        } catch (final IOException e) {
            return null;
        }
    }
}
