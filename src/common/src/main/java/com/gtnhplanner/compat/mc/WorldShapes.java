package com.gtnhplanner.compat.mc;

import com.gtnhplanner.ui.gt.StructureGhosts;

import net.minecraft.world.phys.Vec3;

/**
 * Flat shapes and lines in the world, in world coordinates, as 1.7.10's tessellator drew them over the plan. With
 * {@code through} they show through whatever hides them, else only where they are in view.
 */
public interface WorldShapes {

    /** A four-cornered face; {@code top} colours the last two corners (the same as {@code argb} for a plain face). */
    void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb, int top, boolean through);

    void line(Vec3 from, Vec3 to, int argb, float width, boolean through);

    /**
     * A machine's ghost on the block (x, y, z), its front to {@code facing}: see-through over everything, or with
     * {@code solid} opaque and behind real blocks.
     */
    void ghost(ItemStack machine, int x, int y, int z, int facing, boolean solid);

    /**
     * A multiblock's ghost with its controller on (x, y, z), its front to {@code facing}: behind real blocks, its
     * outside only, see-through or with {@code solid} opaque, leaving out what is built.
     */
    void structure(StructureGhosts.Ghost structure, int x, int y, int z, int facing, boolean solid);

    /**
     * A name and a second line under it on a dark panel at {@code at}, facing the camera and seen through everything;
     * {@code scale} is how big a font pixel is, in blocks.
     */
    void label(Vec3 at, float scale, String name, String far, int nameColour, int farColour);
}
