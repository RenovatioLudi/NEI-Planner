package com.gtnhplanner.ui.world;

import javax.annotation.Nullable;

import net.minecraft.world.phys.Vec3;

import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.World;
import com.gtnhplanner.compat.mc.WorldCamera;
import com.gtnhplanner.ui.theme.Hyb;
import com.gtnhplanner.compat.mc.WorldShapes;
import com.gtnhplanner.ui.gt.StructureGhosts;

/**
 * What the world view marks in the world: outlines, beams and facing arrows. The drawing itself is each version's
 * ({@link com.gtnhplanner.compat.mc.WorldPainter}), which asks for them all with {@link #draw}.
 */
public final class WorldMarks {

    private WorldMarks() {}

    @Nullable
    private static WorldShapes out;

    /** Draws everything the view marks now. */
    public static void draw(final WorldShapes shapes) {
        out = shapes;
        try {
            PlanOverlay.marks();
            PlacementKeys.marks();
            WorldView.marks();
        } finally {
            out = null;
        }
    }

    /**
     * What a machine placed on (x, y, z) facing that way fills, {x0, y0, z0, x1, y1, z1}: its structure's box once
     * built ({@link StructureGhosts}), else its block.
     */
    static double[] extent(@Nullable final ItemStack machine, final StructureGhosts.Needs needs, final int size,
        final int x, final int y, final int z, final int facing) {
        final StructureGhosts.Ghost structure = StructureGhosts.peek(machine, needs, size);
        final double[] b = structure == null ? new double[] { 0, 0, 0, 1, 1, 1 } : structure.box(facing);
        return new double[] { x + b[0], y + b[1], z + b[2], x + b[3], y + b[4], z + b[5] };
    }

    /**
     * A placed machine's ghost: its whole structure as its card needs it, turned to {@code facing}, when it is a
     * multiblock that can be ghosted; else its block, unless {@code builtHere}: see-through, or with {@code solid} as
     * solid blocks.
     */
    static void machineGhost(final ItemStack machine, final StructureGhosts.Needs needs, final int size, final int x,
        final int y, final int z, final int facing, final boolean builtHere, final boolean solid) {
        final StructureGhosts.Ghost structure = StructureGhosts.get(machine, needs, size);
        if (structure != null) out.structure(structure, x, y, z, facing, solid);
        else if (!builtHere) out.ghost(machine, x, y, z, facing, solid);
    }

    /** The camera's distance to a block's centre. */
    static double distance(final int x, final int y, final int z) {
        final Vec3 eye = WorldCamera.eye();
        final double dx = x + 0.5 - eye.x, dy = y + 0.5 - eye.y, dz = z + 0.5 - eye.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** A name and its distance over a block, facing the camera. */
    static void label(final String name, final int x, final int y, final int z) {
        final double d = distance(x, y, z);
        final float scale = (float) (0.012 * Math.max(1, d / 10));
        out.label(
            new Vec3(x + 0.5, y + 1.6 + scale * 12, z + 0.5),
            scale,
            name,
            Math.round(d) + " m",
            Hyb.INK,
            Hyb.MUTED);
    }

    private static int argb(final int rgb, final float alpha) {
        return Math.max(0, Math.min(255, (int) (alpha * 255))) << 24 | rgb & 0xFFFFFF;
    }

    private static void quad(final Vec3 a, final Vec3 b, final Vec3 c, final Vec3 d, final int argb,
        final boolean through) {
        out.quad(a, b, c, d, argb, argb, through);
    }

    private static void line(final Vec3 a, final Vec3 b, final int argb, final float width, final boolean through) {
        out.line(a, b, argb, width, through);
    }

    /**
     * A box {x0, y0, z0, x1, y1, z1} outlined with a faint fill: faint through whatever hides it, full where it is in
     * view. {@code grow} pushes it out past its faces.
     */
    static void outline(final double[] box, final int rgb, final float grow, final float width, final float strength) {
        final double x0 = box[0] - grow, y0 = box[1] - grow, z0 = box[2] - grow, x1 = box[3] + grow, y1 = box[4] + grow,
            z1 = box[5] + grow;
        final Vec3[] c = { new Vec3(x0, y0, z0), new Vec3(x1, y0, z0), new Vec3(x1, y0, z1), new Vec3(x0, y0, z1),
            new Vec3(x0, y1, z0), new Vec3(x1, y1, z0), new Vec3(x1, y1, z1), new Vec3(x0, y1, z1) };
        final int fill = argb(rgb, 0.06f * strength);
        final int[][] faces = { { 0, 1, 2, 3 }, { 4, 7, 6, 5 }, { 0, 4, 5, 1 }, { 3, 2, 6, 7 }, { 0, 3, 7, 4 },
            { 1, 5, 6, 2 } };
        for (final int[] f : faces) quad(c[f[0]], c[f[1]], c[f[2]], c[f[3]], fill, true);
        final int[][] edges = { { 0, 1 }, { 1, 2 }, { 2, 3 }, { 3, 0 }, { 4, 5 }, { 5, 6 }, { 6, 7 }, { 7, 4 },
            { 0, 4 }, { 1, 5 }, { 2, 6 }, { 3, 7 } };
        for (final int[] e : edges) line(c[e[0]], c[e[1]], argb(rgb, 0.35f * strength), width, true);
        for (final int[] e : edges) line(c[e[0]], c[e[1]], argb(rgb, strength), width, false);
    }

    /** A soft column of light from the top of a block up into the sky, seen through everything. */
    static void beam(final int x, final int y, final int z, final int rgb) {
        final double r = 0.12, mx = x + 0.5, mz = z + 0.5;
        final int top = World.ceiling();
        final double[][] corner = { { -r, -r }, { r, -r }, { r, r }, { -r, r } };
        for (int side = 0; side < 4; side++) {
            final double[] a = corner[side], b = corner[(side + 1) % 4];
            out.quad(
                new Vec3(mx + a[0], y + 1, mz + a[1]),
                new Vec3(mx + b[0], y + 1, mz + b[1]),
                new Vec3(mx + b[0], top, mz + b[1]),
                new Vec3(mx + a[0], top, mz + a[1]),
                90 << 24 | rgb,
                rgb & 0xFFFFFF,
                true);
        }
    }

    /**
     * Which way a placed machine faces, on its box {x0, y0, z0, x1, y1, z1}: the face its front is on, lit, and an
     * arrow on the ground out from it (facing 0 south, 1 west, 2 north, 3 east), so a turn always shows, whatever the
     * machine looks like.
     */
    static void front(final double[] b, final int facing, final int rgb, final float strength) {
        final int f = facing & 3;
        final double nx = f == 1 ? -1 : f == 3 ? 1 : 0, nz = f == 0 ? 1 : f == 2 ? -1 : 0;
        final double g = 0.01;
        // The face: its corners, from bottom left to top left as seen from in front.
        final double fx0, fz0, fx1, fz1;
        if (nz != 0) {
            final double z = nz > 0 ? b[5] + g : b[2] - g;
            fx0 = b[0];
            fx1 = b[3];
            fz0 = fz1 = z;
        } else {
            final double x = nx > 0 ? b[3] + g : b[0] - g;
            fz0 = b[2];
            fz1 = b[5];
            fx0 = fx1 = x;
        }
        final double y0 = b[1], y1 = b[4];
        final Vec3[] face = { new Vec3(fx0, y0, fz0), new Vec3(fx1, y0, fz1), new Vec3(fx1, y1, fz1),
            new Vec3(fx0, y1, fz0) };
        quad(face[0], face[1], face[2], face[3], argb(rgb, 40 / 255f * strength), true);
        // The arrow: out from the middle of the face's bottom edge, along the ground.
        final double mx = (fx0 + fx1) / 2, mz = (fz0 + fz1) / 2, ay = y0 + 0.03;
        final double px = -nz, pz = nx;
        final Vec3 left = new Vec3(mx + nx * 0.15 + px * 0.35, ay, mz + nz * 0.15 + pz * 0.35),
            right = new Vec3(mx + nx * 0.15 - px * 0.35, ay, mz + nz * 0.15 - pz * 0.35),
            tip = new Vec3(mx + nx * 0.85, ay, mz + nz * 0.85);
        for (final boolean seen : new boolean[] { false, true }) {
            quad(left, right, tip, tip, argb(rgb, (seen ? 200 : 70) / 255f * strength), !seen);
            final int edge = argb(rgb, (seen ? 255 : 90) / 255f * strength);
            for (int i = 0; i < 4; i++) line(face[i], face[(i + 1) % 4], edge, seen ? 2.5f : 1.5f, !seen);
        }
    }
}
