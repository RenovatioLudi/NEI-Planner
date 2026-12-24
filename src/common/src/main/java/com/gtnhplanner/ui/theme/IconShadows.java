package com.gtnhplanner.ui.theme;

import java.util.HashMap;
import java.util.Map;

import com.gtnhplanner.compat.gl.Gfx;
import com.gtnhplanner.compat.mc.Item;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.Sprites;

/**
 * An item icon's silhouette, for the shadow under it. GTNH drew every icon into an offscreen atlas and drew that in
 * black. Here a flat item's sprite is drawn in black, and a block casts the hexagon the game shows a cube as, so a
 * stair or a slab casts a whole cube's shadow.
 */
public final class IconShadows {

    private static final Map<String, Sprites.Shadow> SHADOWS = new HashMap<>();

    /** The corners of a block in its 16 by 16 slot (the slot's 30 and 225 degree view), counterclockwise. */
    private static final float[][] CUBE = { { 8, 0.13f }, { 0.93f, 3.67f }, { 0.93f, 12.33f }, { 8, 15.87f },
        { 15.07f, 12.33f }, { 15.07f, 3.67f } };

    private IconShadows() {}

    public static void draw(final ItemStack stack, final float x, final float y, final float size, final int argb) {
        if (stack == null || stack.getItem() == null || argb >>> 24 == 0) return;
        final String key = Item.itemRegistry.getNameForObject(stack.getItem()) + ":" + stack.meta();
        if (!SHADOWS.containsKey(key)) SHADOWS.put(key, Sprites.shadow(stack));
        final Sprites.Shadow shadow = SHADOWS.get(key);
        if (shadow == null) return;
        if (shadow.cube()) {
            cube(x, y, size / 16f, argb);
            return;
        }
        final int before = Gfx.colorArgb();
        set(argb);
        Gfx.texture(shadow.texture(), x, y, size, size, 0, 0, 1, shadow.v1());
        set(before);
    }

    private static void set(final int argb) {
        Gfx.color((argb >> 16 & 0xFF) / 255f, (argb >> 8 & 0xFF) / 255f, (argb & 0xFF) / 255f, (argb >>> 24) / 255f);
    }

    private static void cube(final float x, final float y, final float unit, final int argb) {
        final float[] xy = new float[36];
        final int[] colors = new int[18];
        for (int i = 0; i < 6; i++) {
            final float[] from = CUBE[i], to = CUBE[(i + 1) % 6];
            final float[] triangle = { 8, 8, from[0], from[1], to[0], to[1] };
            for (int corner = 0; corner < 3; corner++) {
                xy[i * 6 + corner * 2] = x + triangle[corner * 2] * unit;
                xy[i * 6 + corner * 2 + 1] = y + triangle[corner * 2 + 1] * unit;
                colors[i * 3 + corner] = argb;
            }
        }
        Gfx.triangles(xy, colors, 18);
    }

    public static boolean icon(final ItemStack stack, final float x, final float y, final float size) {
        return false;
    }
}
