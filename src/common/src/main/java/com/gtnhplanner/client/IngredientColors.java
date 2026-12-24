package com.gtnhplanner.client;

import java.util.HashMap;
import java.util.Map;

import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.compat.jei.JeiFluids;
import com.gtnhplanner.compat.mc.Fluid;
import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.Item;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.Sprites;
import com.gtnhplanner.mui.utils.Color;

/**
 * Derives a representative color for an ingredient from its sprite, so ports and edges can be
 * told apart by what flows through them.
 *
 * <p>
 * The color is the modal color of the sprite's opaque pixels: pixels are binned at 5 bits per
 * channel and the average color of the fullest bin wins. This tracks the dominant material color
 * (e.g. copper orange) instead of being washed out by outlines and shading the way a plain
 * average is.
 */
public final class IngredientColors {

    private static final Map<String, Integer> CACHE = new HashMap<>();
    private static final int ALPHA_OPAQUE_MIN = 128;

    private static final int UNKNOWN = -1;
    private static final int RGB_MASK = 0xFFFFFF;

    /** A derived color and the opaque-pixel count that backs it (its weight when blending). */
    private record ModalColor(int rgb, long weight) {}

    private IngredientColors() {}

    /**
     * Contrast outline for a color: light outline under dark colors, dark outline under light
     * ones, so derived colors read on any world background.
     */
    public static int outlineFor(final int color) {
        return Color.getLuminance(color) < 0.5f ? PlannerColors.EDGE_OUTLINE_LIGHT.getColor()
            : PlannerColors.EDGE_OUTLINE_DARK.getColor();
    }

    /**
     * Modal sprite color for an item stack, bare RGB, -1 when none is derivable; the ITEM
     * resource's color provider.
     */
    public static int itemColor(final ItemStack stack) {
        if (stack == null || stack.getItem() == null) return UNKNOWN;
        if (stack.fluid() != null) return fluidColor(stack.fluid());
        final String key = "item:" + Item.itemRegistry.getNameForObject(stack.getItem()) + ":" + stack.meta();
        return CACHE.computeIfAbsent(key, k -> {
            try {
                final Sprites.Pixels sprite = Sprites.of(stack);
                final ModalColor modal = sprite == null ? null
                    : modeWithOutlineFallback(sprite.argb(), sprite.width(), sprite.height());
                if (modal == null) {
                    GtnhPlanner.LOG.debug("No sprite color derivable for {}, using type fallback", k);
                    return UNKNOWN;
                }
                return logColor(k, modal.rgb(), "sprite");
            } catch (final Exception e) {
                GtnhPlanner.LOG.debug("Sprite color derivation failed for {}: {}", k, e.toString());
                return UNKNOWN;
            }
        });
    }

    /** Fluid counterpart of {@link #itemColor}; the FLUID resource's color provider. */
    public static int fluidColor(final FluidStack fluidStack) {
        if (fluidStack == null || fluidStack.getFluid() == null) return UNKNOWN;
        final Fluid fluid = fluidStack.getFluid();
        final String key = "fluid:" + fluid.getName();
        final Integer cached = CACHE.get(key);
        if (cached != null) return cached;
        final int rgb = fluid.isIngredient() ? com.gtnhplanner.compat.jei.JeiIngredients.color(fluid.getName())
            : JeiFluids.color(fluid.vanilla());
        // Not cached until the recipe viewer is up to say.
        if (rgb != UNKNOWN) CACHE.put(key, logColor(key, rgb, "fluid-color"));
        return rgb;
    }

    private static ModalColor modeWithOutlineFallback(final int[] pixels, final int width, final int height) {
        ModalColor result = histogramMode(pixels, width, height, true);
        if (result == null) result = histogramMode(pixels, width, height, false);
        return result;
    }

    /** Bin at 5 bits/channel; per-bin sums let the winning bin be averaged smoothly. */
    private static ModalColor histogramMode(final int[] pixels, final int width, final int height,
        final boolean erodeOutline) {
        final Map<Integer, long[]> bins = new HashMap<>();
        long opaque = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                final int argb = pixels[y * width + x];
                if (Color.getAlpha(argb) < ALPHA_OPAQUE_MIN) continue;
                if (erodeOutline && touchesTransparency(pixels, width, height, x, y)) continue;
                opaque++;
                final int r = Color.getRed(argb);
                final int g = Color.getGreen(argb);
                final int b = Color.getBlue(argb);
                final int bin = (r >> 3) << 10 | (g >> 3) << 5 | b >> 3;
                final long[] acc = bins.computeIfAbsent(bin, x2 -> new long[4]);
                acc[0]++;
                acc[1] += r;
                acc[2] += g;
                acc[3] += b;
            }
        }
        // Saturation-weighted mode: pale sprites (diamond, gases) fragment their gradient over
        // many near-white bins while pure white concentrates in one, so plain counts pick white.
        // Weighting by saturation prefers the sprite's characteristic hue; for genuinely
        // achromatic items (salt, dusts) all bins score equally and the biggest still wins.
        long[] best = null;
        double bestScore = -1;
        for (final long[] acc : bins.values()) {
            final double r = (double) acc[1] / acc[0];
            final double g = (double) acc[2] / acc[0];
            final double b = (double) acc[3] / acc[0];
            final double max = Math.max(r, Math.max(g, b));
            final double saturation = max <= 0 ? 0 : (max - Math.min(r, Math.min(g, b))) / max;
            final double score = acc[0] * (0.35 + saturation);
            if (score > bestScore) {
                bestScore = score;
                best = acc;
            }
        }
        if (best == null) return null;
        final int rgb = Color.rgb((int) (best[1] / best[0]), (int) (best[2] / best[0]), (int) (best[3] / best[0]))
            & RGB_MASK;
        return new ModalColor(rgb, opaque);
    }

    /** True if a 4-neighbor is transparent; out-of-bounds neighbors count as opaque. */
    private static boolean touchesTransparency(final int[] pixels, final int width, final int height, final int x,
        final int y) {
        return isTransparent(pixels, width, height, x - 1, y) || isTransparent(pixels, width, height, x + 1, y)
            || isTransparent(pixels, width, height, x, y - 1)
            || isTransparent(pixels, width, height, x, y + 1);
    }

    private static boolean isTransparent(final int[] pixels, final int width, final int height, final int x,
        final int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return false;
        return Color.getAlpha(pixels[y * width + x]) < ALPHA_OPAQUE_MIN;
    }

    private static int logColor(final String key, final int rgb, final String source) {
        GtnhPlanner.LOG.debug("Ingredient color {} -> #{} via {}", key, String.format("%06X", rgb), source);
        return rgb;
    }
}
