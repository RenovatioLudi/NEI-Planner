package com.gtnhplanner.compat.gtceu;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * A GregTech CEu multiblock's structure, from the shapes its definition gives its recipe-page preview. Read by
 * reflection, as the rest of GregTech is.
 */
public final class GtceuStructure {

    private GtceuStructure() {}

    /** The most blocks a ghost is made of, as 1.7.10's was. */
    private static final int MAX_BLOCKS = 6000;

    /** A block of a structure: where it is from its controller, and its state, the controller's front to the south. */
    public record Part(int x, int y, int z, BlockState state) {}

    /** A structure at one of its sizes: its blocks, the step (1 the smallest; 0 for one size) and the most there are. */
    public record Shape(List<Part> parts, int size, int sizes) {}

    /** Whether the block of this item is a GregTech multiblock's controller. */
    public static boolean multiblock(final ItemStack stack) {
        return definition(stack) != null;
    }

    /** Each item's multiblock definition, or none: asked for every placement every frame, read by reflection once. */
    private static final Map<Item, Optional<Object>> DEFINITIONS = new HashMap<>();

    private static Object definition(final ItemStack stack) {
        if (!GtceuGame.loaded() || stack == null || !(stack.getItem() instanceof final BlockItem item)) return null;
        return DEFINITIONS.computeIfAbsent(item, i -> {
            final Object definition = GtceuGame.get(item.getBlock(), "definition");
            final Class<?> multiblock = GtceuGame
                .type("com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition");
            return Optional.ofNullable(multiblock != null && multiblock.isInstance(definition) ? definition : null);
        })
            .orElse(null);
    }

    /**
     * The structure as a card needs it: with its coil, and at {@code size}, or with 0 the smallest that holds its
     * recipe's fluid outputs (an output hatch each) and item inputs (an input bus each). Null when there is none.
     */
    public static Shape shape(final ItemStack stack, final int coilHeat, final int fluidOutputs, final int itemInputs,
        final int size) {
        final Object definition = definition(stack);
        if (definition == null) return null;
        final Block controller = ((BlockItem) stack.getItem()).getBlock();
        if (!(GtceuGame.get(definition, "getMatchingShapes") instanceof final List<?> shapes)) return null;
        final List<List<Part>> all = new ArrayList<>();
        for (final Object shape : shapes) {
            final List<Part> parts = parts(GtceuGame.get(shape, "getBlocks"), controller);
            if (parts != null && parts.size() > 1 && parts.size() <= MAX_BLOCKS) all.add(parts);
        }
        if (all.isEmpty()) return null;
        // Of the shapes that differ only in their coils, those with the card's coil, else the coldest.
        int coldest = Integer.MAX_VALUE;
        boolean has = false;
        for (final List<Part> parts : all) {
            final int heat = coilHeat(parts);
            if (heat > 0) coldest = Math.min(coldest, heat);
            if (heat == coilHeat && heat > 0) has = true;
        }
        final int want = has ? coilHeat : coldest;
        // One shape for each size, smallest first.
        final Map<String, List<Part>> sizes = new LinkedHashMap<>();
        all.sort(Comparator.comparingInt(List::size));
        for (final List<Part> parts : all) {
            final int heat = coilHeat(parts);
            if (heat > 0 && heat != want) continue;
            sizes.putIfAbsent(measure(parts), parts);
        }
        if (sizes.isEmpty()) return null;
        final List<List<Part>> steps = new ArrayList<>(sizes.values());
        int step = size > 0 ? Math.min(size, steps.size()) : 0;
        if (step == 0) {
            step = steps.size();
            for (int i = 0; i < steps.size(); i++) {
                if (count(steps.get(i), "output_hatch") >= fluidOutputs && count(steps.get(i), "input_bus") >= itemInputs) {
                    step = i + 1;
                    break;
                }
            }
        }
        final boolean sized = steps.size() > 1;
        return new Shape(steps.get(step - 1), sized ? step : 0, sized ? steps.size() : 0);
    }

    /** A shape's blocks from its controller, turned so the controller faces south; null when it has no controller. */
    private static List<Part> parts(final Object blocks, final Block controller) {
        if (blocks == null || !blocks.getClass()
            .isArray()) return null;
        final List<Part> found = new ArrayList<>();
        Part centre = null;
        for (int x = 0; x < Array.getLength(blocks); x++) {
            final Object plane = Array.get(blocks, x);
            if (plane == null) continue;
            for (int y = 0; y < Array.getLength(plane); y++) {
                final Object row = Array.get(plane, y);
                if (row == null) continue;
                for (int z = 0; z < Array.getLength(row); z++) {
                    if (!(GtceuGame.get(Array.get(row, z), "getBlockState") instanceof final BlockState state)
                        || state.isAir()) continue;
                    final Part part = new Part(x, y, z, state);
                    found.add(part);
                    if (state.getBlock() == controller) centre = part;
                }
            }
        }
        if (centre == null) return null;
        final Direction front = front(centre.state());
        // Quarter turns from the controller's front round to the south.
        final int turns = front == null ? 0 : (4 - front.get2DDataValue()) & 3;
        final Rotation rotation = turns == 1 ? Rotation.CLOCKWISE_90
            : turns == 2 ? Rotation.CLOCKWISE_180 : turns == 3 ? Rotation.COUNTERCLOCKWISE_90 : Rotation.NONE;
        final List<Part> parts = new ArrayList<>(found.size());
        for (final Part p : found) {
            int dx = p.x() - centre.x(), dz = p.z() - centre.z();
            for (int i = 0; i < turns; i++) {
                final int was = dx;
                dx = -dz;
                dz = was;
            }
            parts.add(new Part(dx, p.y() - centre.y(), dz, p.state()
                .rotate(rotation)));
        }
        return parts;
    }

    /** The way a block with a level facing faces; null for any other. */
    private static Direction front(final BlockState state) {
        for (final Property<?> property : state.getProperties()) {
            if (!property.getName()
                .equals("facing")) continue;
            final Object value = state.getValue(property);
            if (value instanceof final Direction facing && facing.getStepY() == 0) return facing;
        }
        return null;
    }

    /** The heat of the coils in a structure; 0 when it has none. */
    private static int coilHeat(final List<Part> parts) {
        for (final Part p : parts) {
            for (final GtceuGame.CoilInfo coil : GtceuGame.coils()) {
                if (coil.stack()
                    .getItem() == p.state()
                        .getBlock()
                        .asItem())
                    return coil.heat();
            }
        }
        return 0;
    }

    private static int count(final List<Part> parts, final String kind) {
        int n = 0;
        for (final Part p : parts) if (p.state()
            .getBlock()
            .getDescriptionId()
            .contains(kind)) n++;
        return n;
    }

    /** What tells one size of a structure from another: how many blocks, and how far it reaches. */
    private static String measure(final List<Part> parts) {
        int x0 = 0, y0 = 0, z0 = 0, x1 = 0, y1 = 0, z1 = 0;
        for (final Part p : parts) {
            x0 = Math.min(x0, p.x());
            y0 = Math.min(y0, p.y());
            z0 = Math.min(z0, p.z());
            x1 = Math.max(x1, p.x());
            y1 = Math.max(y1, p.y());
            z1 = Math.max(z1, p.z());
        }
        return parts.size() + " " + x0 + " " + y0 + " " + z0 + " " + x1 + " " + y1 + " " + z1;
    }
}
