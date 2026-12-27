package com.gtnhplanner.compat.mc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.gtnhplanner.compat.gtceu.GtceuStructure;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

//#if >=26.1.2
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.joml.Vector3fc;
//#else
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
//#endif

/**
 * A machine's block model as the world view's ghost, or a whole structure's: its quads in world coordinates, shaded by
 * the side they face; a lone machine at 0.96 of a block, as 1.7.10 drew it.
 */
public final class GhostModel {

    private GhostModel() {}

    /** A corner: where in the world, where on the block atlas, and its colour (shade, tint and alpha). */
    public record Corner(double x, double y, double z, float u, float v, int argb) {}

    /** A block's quads to draw at the block (x, y, z), four corners each. */
    public record Placed(double x, double y, double z, List<Corner> corners) {}

    private static final Direction[] SIDES = { Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH,
        Direction.WEST, Direction.EAST, null };

    /**
     * The ghost of {@code machine} on the block (x, y, z), its front to {@code facing} (0 south, 1 west, 2 north, 3
     * east), see-through at {@code alpha}. Empty for an item that is not a block.
     */
    public static List<Corner> of(final ItemStack machine, final int x, final int y, final int z, final int facing,
        final float alpha) {
        final List<Corner> corners = new ArrayList<>();
        if (!(machine.vanilla()
            .getItem() instanceof final BlockItem item)) return corners;
        final Direction front = Direction.from2DDataValue(facing & 3);
        BlockState state = item.getBlock()
            .defaultBlockState();
        // A block with a facing of its own is set to it; any other is turned whole.
        final BlockState faced = faced(state, front);
        final int turns = faced == null ? facing & 3 : 0;
        if (faced != null) state = faced;
        try {
            quads(corners, state, x, y, z, turns, 0.96, Math.round(alpha * 255), side -> false);
        } catch (final RuntimeException e) {
            // A model that needs what only a placed block has: no ghost.
            corners.clear();
        }
        return corners;
    }

    // region Structures

    /** A block of a structure at one facing: where from the controller, and its faces that no other block hides. */
    private record Cell(BlockPos at, BlockState state, List<Corner> corners) {}

    /** Each structure's cells, by facing and alpha, made once. */
    private static final Map<List<GtceuStructure.Part>, Map<Integer, List<Cell>>> CELLS = new IdentityHashMap<>();
    /** The models they were made from: a resource reload makes new ones, and the cells are made again. */
    private static Object models;

    /** A structure's placement: which of its blocks stand built there, and when that was last looked at (ms). */
    private record Spot(int dim, int x, int y, int z, int key) {}

    private record Built(boolean[] blocks, long at) {}

    private static final Map<List<GtceuStructure.Part>, Map<Spot, Built>> BUILT = new IdentityHashMap<>();
    private static final long RECHECK_MS = 500;

    /** Clears all cached structure cells and built-state snapshots (when leaving or reloading a world). */
    public static void clear() {
        CELLS.clear();
        BUILT.clear();
        models = null;
    }

    /**
     * Adds a structure with its controller on the block (x, y, z) and its front to {@code facing}, leaving out every
     * block already built there.
     */
    public static void structure(final List<Placed> out, final List<GtceuStructure.Part> parts, final int x,
        final int y, final int z, final int facing, final float alpha) {
        final Level level = Minecraft.getInstance().level;
        if (level == null) return;
        final int turns = facing & 3, shade = Math.round(alpha * 255), key = shade << 2 | turns;
        //#if >=26.1.2
        final Object stamp = Minecraft.getInstance()
            .getModelManager()
            .getBlockStateModelSet();
        //#else
        final Object stamp = Minecraft.getInstance()
            .getModelManager()
            .getMissingModel();
        //#endif
        if (stamp != models) {
            models = stamp;
            CELLS.clear();
            BUILT.clear();
        }
        final List<Cell> cells = CELLS.computeIfAbsent(parts, p -> new HashMap<>())
            .computeIfAbsent(key, k -> cells(parts, turns, shade));
        final Map<Spot, Built> spots = BUILT.computeIfAbsent(parts, p -> new HashMap<>());
        final int dim = World.Provider.dimensionId(level);
        final Spot spot = new Spot(dim, x, y, z, key);
        final long now = System.currentTimeMillis();
        Built built = spots.get(spot);
        if (built == null || now - built.at() >= RECHECK_MS) {
            final boolean[] there = new boolean[cells.size()];
            for (int i = 0; i < there.length; i++) {
                final Cell c = cells.get(i);
                there[i] = level.getBlockState(c.at()
                    .offset(x, y, z))
                    .getBlock() == c.state()
                        .getBlock();
            }
            if (spots.size() > 1000) spots.clear();
            built = new Built(there, now);
            spots.put(spot, built);
        }
        for (int i = 0; i < cells.size(); i++) {
            final Cell c = cells.get(i);
            if (!built.blocks()[i] && !c.corners()
                .isEmpty()) out.add(
                    new Placed(
                        x + c.at()
                            .getX(),
                        y + c.at()
                            .getY(),
                        z + c.at()
                            .getZ(),
                        c.corners()));
        }
    }

    private static List<Cell> cells(final List<GtceuStructure.Part> parts, final int turns, final int alpha) {
        final Rotation rotation = turns == 1 ? Rotation.CLOCKWISE_90
            : turns == 2 ? Rotation.CLOCKWISE_180 : turns == 3 ? Rotation.COUNTERCLOCKWISE_90 : Rotation.NONE;
        final Map<BlockPos, BlockState> structure = new HashMap<>();
        for (final GtceuStructure.Part p : parts) {
            int dx = p.x(), dz = p.z();
            for (int i = 0; i < turns; i++) {
                final int was = dx;
                dx = -dz;
                dz = was;
            }
            structure.put(new BlockPos(dx, p.y(), dz), p.state()
                .rotate(rotation));
        }
        final List<Cell> cells = new ArrayList<>(structure.size());
        structure.forEach((at, state) -> {
            final List<Corner> corners = new ArrayList<>();
            try {
                quads(corners, state, 0, 0, 0, 0, 1, alpha, side -> {
                    final BlockState next = structure.get(at.relative(side));
                    return next != null && next.canOcclude();
                });
            } catch (final RuntimeException e) {
                corners.clear();
            }
            cells.add(new Cell(at, state, corners));
        });
        return cells;
    }

    // endregion

    @SuppressWarnings("unchecked")
    private static BlockState faced(final BlockState state, final Direction front) {
        for (final Property<?> property : state.getProperties()) {
            if (!property.getName()
                .equals("facing") || property.getValueClass() != Direction.class) continue;
            final Property<Direction> facing = (Property<Direction>) property;
            if (facing.getPossibleValues()
                .contains(front)) return state.setValue(facing, front);
        }
        return null;
    }

    /** A corner of a quad, from the model's place in the block to the world. */
    private static Corner corner(final float mx, final float my, final float mz, final float u, final float v,
        final int x, final int y, final int z, final int turns, final double scale, final int argb) {
        double dx = mx - 0.5, dz = mz - 0.5;
        for (int i = 0; i < turns; i++) {
            final double was = dx;
            dx = -dz;
            dz = was;
        }
        return new Corner(x + 0.5 + dx * scale, y + 0.5 + (my - 0.5) * scale, z + 0.5 + dz * scale, u, v, argb);
    }

    private static int colour(Direction side, final int turns, final int tint, final int alpha) {
        if (side.getStepY() == 0) for (int i = 0; i < turns; i++) side = side.getClockWise();
        final float shade = side == Direction.UP ? 1f
            : side == Direction.DOWN ? 0.5f : side.getStepZ() != 0 ? 0.8f : 0.6f;
        final int r = (int) ((tint >> 16 & 0xFF) * shade), g = (int) ((tint >> 8 & 0xFF) * shade),
            b = (int) ((tint & 0xFF) * shade);
        return alpha << 24 | r << 16 | g << 8 | b;
    }

    //#if >=26.1.2
    private static void quads(final List<Corner> out, final BlockState state, final int x, final int y, final int z,
        final int turns, final double scale, final int alpha, final Predicate<Direction> hidden) {
        final Minecraft mc = Minecraft.getInstance();
        final RandomSource random = RandomSource.create(42L);
        final List<BlockStateModelPart> parts = new ArrayList<>();
        mc.getModelManager()
            .getBlockStateModelSet()
            .get(state)
            .collectParts(random, parts);
        for (final BlockStateModelPart part : parts) for (final Direction side : SIDES) {
            if (side != null && hidden.test(side)) continue;
            for (final BakedQuad quad : part.getQuads(side)) {
                int tint = 0xFFFFFF;
                if (quad.materialInfo()
                    .isTinted()) {
                    final BlockTintSource source = mc.getBlockColors()
                        .getTintSource(
                            state,
                            quad.materialInfo()
                                .tintIndex());
                    if (source != null) tint = source.color(state);
                }
                final int argb = colour(quad.direction(), turns, tint, alpha);
                for (int i = 0; i < 4; i++) {
                    final Vector3fc at = quad.position(i);
                    final long uv = quad.packedUV(i);
                    out.add(
                        corner(at.x(), at.y(), at.z(), UVPair.unpackU(uv), UVPair.unpackV(uv), x, y, z, turns, scale,
                            argb));
                }
            }
        }
    }
    //#else
    private static void quads(final List<Corner> out, final BlockState state, final int x, final int y, final int z,
        final int turns, final double scale, final int alpha, final Predicate<Direction> hidden) {
        final Minecraft mc = Minecraft.getInstance();
        final BakedModel model = mc.getBlockRenderer()
            .getBlockModel(state);
        final RandomSource random = RandomSource.create();
        for (final Direction side : SIDES) {
            if (side != null && hidden.test(side)) continue;
            random.setSeed(42L);
            for (final BakedQuad quad : model.getQuads(state, side, random)) {
                int tint = 0xFFFFFF;
                if (quad.isTinted()) tint = mc.getBlockColors()
                    .getColor(state, null, null, quad.getTintIndex());
                final int argb = colour(quad.getDirection(), turns, tint, alpha);
                final int[] data = quad.getVertices();
                final int stride = data.length / 4;
                for (int i = 0; i < 4; i++) {
                    final int at = i * stride;
                    out.add(
                        corner(
                            Float.intBitsToFloat(data[at]),
                            Float.intBitsToFloat(data[at + 1]),
                            Float.intBitsToFloat(data[at + 2]),
                            Float.intBitsToFloat(data[at + 4]),
                            Float.intBitsToFloat(data[at + 5]),
                            x,
                            y,
                            z,
                            turns,
                            scale,
                            argb));
                }
            }
        }
    }
    //#endif
}
