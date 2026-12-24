package com.gtnhplanner.ui.gt;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.compat.gtceu.GtceuStructure;
import com.gtnhplanner.compat.mc.ItemStack;

/**
 * Whole GregTech CEu multiblocks as ghosts in the world, for cards placed there: the structure as its definition gives
 * it, kept, then drawn block by block wherever a card is placed, turned to face the way it was placed. Real blocks hide
 * the ghost where they stand, so a structure half built shows what is left to build.
 *
 * <p>
 * A structure is taken as the card needs it ({@link Needs}): with the card's coil, a distillation tower's height for
 * its recipe's fluid outputs and an assembly line's length for its item inputs; a placement can set the size itself.
 */
public final class StructureGhosts {

    /**
     * What a card asks of its structure: its coil (the coil's heat, 0 for none), and the most fluid outputs and item
     * inputs of its recipes.
     */
    public record Needs(int coilHeat, int fluidOutputs, int itemInputs) {

        public static final Needs NONE = new Needs(0, 0, 0);
    }

    /**
     * A structure's ghost: its blocks, how far it reaches from the controller each way (its front to the south), and
     * its size: the step it is at and the most there are, both 0 for a structure of one size.
     */
    public record Ghost(List<GtceuStructure.Part> parts, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
        int size, int sizes) {

        /**
         * The box the structure fills, turned to {@code facing}, from the controller block's corner: {x0, y0, z0, x1,
         * y1, z1}.
         */
        public double[] box(final int facing) {
            final int[] a = turn(minX, minZ, facing), b = turn(maxX, maxZ, facing);
            return new double[] { Math.min(a[0], b[0]), minY, Math.min(a[1], b[1]), Math.max(a[0], b[0]) + 1, maxY + 1,
                Math.max(a[1], b[1]) + 1 };
        }

        /** Whether the structure comes in more than one size. */
        public boolean sized() {
            return sizes > 1;
        }

        /** How many blocks it has. */
        public int blocks() {
            return parts.size();
        }
    }

    /** A block's {dx, dz} from the controller, turned to {@code facing}: where it stands in the world. */
    public static int[] turn(final int dx, final int dz, final int facing) {
        return switch (facing & 3) {
            case 1 -> new int[] { -dz, dx };
            case 2 -> new int[] { -dx, -dz };
            case 3 -> new int[] { dz, -dx };
            default -> new int[] { dx, dz };
        };
    }

    /** What a structure is kept by. */
    private record Key(Object controller, Needs needs, int size) {}

    private static final Map<Key, Ghost> GHOSTS = new HashMap<>();
    /** Controllers with no structure to show: they keep their block. */
    private static final Set<Key> NONE = new HashSet<>();
    /** At most one structure built a frame: building one can take tens of milliseconds. */
    private static long builtAt;

    private StructureGhosts() {}

    @Nullable
    private static Key key(@Nullable final ItemStack controller, final Needs needs, final int size) {
        if (controller == null || !GtceuStructure.multiblock(controller.vanilla())) return null;
        return new Key(
            controller.vanilla()
                .getItem(),
            needs,
            size);
    }

    /** The ghost already built for a controller as a card needs it at a size (0: as its recipe needs), or null. */
    @Nullable
    public static Ghost peek(@Nullable final ItemStack controller, final Needs needs, final int size) {
        final Key key = key(controller, needs, size);
        return key == null ? null : GHOSTS.get(key);
    }

    /**
     * The ghost for a controller as a card needs it at a size (0: as its recipe needs), built the first time it is
     * asked for (one a frame), or null: not a GregTech multiblock, not built yet this frame, or it cannot be built.
     * Render thread only.
     */
    @Nullable
    public static Ghost get(@Nullable final ItemStack controller, final Needs needs, final int size) {
        final Key key = key(controller, needs, size);
        if (key == null || NONE.contains(key)) return null;
        final Ghost known = GHOSTS.get(key);
        if (known != null) return known;
        final long now = System.nanoTime();
        if (now - builtAt < 50_000_000L) return null;
        builtAt = now;
        Ghost made = null;
        try {
            made = build(controller, needs, size);
        } catch (final LinkageError | RuntimeException e) {
            GtnhPlanner.LOG.warn("Could not ghost multiblock {}", controller, e);
        }
        if (made == null) NONE.add(key);
        else GHOSTS.put(key, made);
        return made;
    }

    @Nullable
    private static Ghost build(final ItemStack controller, final Needs needs, final int size) {
        final GtceuStructure.Shape shape = GtceuStructure
            .shape(controller.vanilla(), needs.coilHeat(), needs.fluidOutputs(), needs.itemInputs(), size);
        if (shape == null) return null;
        int minX = 0, minY = 0, minZ = 0, maxX = 0, maxY = 0, maxZ = 0;
        for (final GtceuStructure.Part p : shape.parts()) {
            minX = Math.min(minX, p.x());
            minY = Math.min(minY, p.y());
            minZ = Math.min(minZ, p.z());
            maxX = Math.max(maxX, p.x());
            maxY = Math.max(maxY, p.y());
            maxZ = Math.max(maxZ, p.z());
        }
        return new Ghost(shape.parts(), minX, minY, minZ, maxX, maxY, maxZ, shape.size(), shape.sizes());
    }

    /** A ghost's blocks, each {dx, dy, dz} from the controller with its front to the south. */
    public static List<int[]> blocks(final Ghost ghost) {
        final List<int[]> blocks = new ArrayList<>(ghost.parts().size());
        for (final GtceuStructure.Part p : ghost.parts()) blocks.add(new int[] { p.x(), p.y(), p.z() });
        return blocks;
    }

    /**
     * How far above a picked spot a machine's controller goes so the structure's bottom stands on it: 0 for anything
     * without a ghost built yet.
     */
    public static int lift(@Nullable final ItemStack controller, final Needs needs, final int size) {
        final Ghost g = peek(controller, needs, size);
        return g == null ? 0 : -g.minY();
    }

    /** Moves whenever a structure's ghost is made or found impossible: what fills a placed spot may have changed. */
    public static int generation() {
        return GHOSTS.size() + NONE.size();
    }
}
