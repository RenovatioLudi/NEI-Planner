package com.gtnhplanner.ui.world;

import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.gtnhplanner.compat.gl.GL11;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.ScaledResolution;
import com.gtnhplanner.compat.mc.World;
import com.gtnhplanner.data.flowchart.Graph;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.ui.Planner;
import com.gtnhplanner.ui.gt.StructureGhosts;
import com.gtnhplanner.ui.theme.Hyb;

/**
 * Placing a plan card in the world. Started from the card's place key: the planner closes, and the card's machine shows
 * as a ghost on an imaginary block in front of the face under the crosshair (a multiblock standing on it); a left-click
 * places the card there (taking the spot from any other card), and the player stays in the world. R turns it, [ and ]
 * size a structure that comes in sizes. A right-click or Esc gives up; opening the planner ends it too. Also picks up
 * one placement to put it down elsewhere ({@link #move}).
 */
public final class LinkPicker {

    public static final LinkPicker INSTANCE = new LinkPicker();

    @Nullable
    private Graph graph;
    @Nullable
    private UUID nodeId;
    private String name = "";
    @Nullable
    private ItemStack machine;
    private StructureGhosts.Needs needs = StructureGhosts.Needs.NONE;
    /** How many of the card's machines can be placed, and how many have been this time. */
    private int max = 1, placed;
    /**
     * Quarter turns clockwise from the facing it takes (toward the player, or a moved placement's own), and the
     * structure's size (0: as its recipe needs).
     */
    private int turn, size;
    /** The placement being moved, or null when placing. */
    @Nullable
    private int[] moving;
    /** Set from a menu or an event: the screen changes on the next tick, outside them. */
    private boolean starting, finishing;

    private LinkPicker() {}

    /**
     * Starts picking spots for a card, one for each of its {@code machines} (at least one); the planner closes on the
     * next tick.
     */
    public static void start(final Graph graph, final UUID nodeId, final String name, @Nullable final ItemStack machine,
        final StructureGhosts.Needs needs, final int machines) {
        begin(graph, nodeId, name, machine, needs);
        INSTANCE.max = Math.max(1, machines);
    }

    /** Picks up one of a card's placements, to put it down elsewhere as it is (its facing and size kept). */
    static void move(final Graph graph, final UUID nodeId, final String name, @Nullable final ItemStack machine,
        final StructureGhosts.Needs needs, final int[] link) {
        begin(graph, nodeId, name, machine, needs);
        INSTANCE.moving = link.clone();
        INSTANCE.size = WorldLinks.size(link);
    }

    private static void begin(final Graph graph, final UUID nodeId, final String name,
        @Nullable final ItemStack machine, final StructureGhosts.Needs needs) {
        // Placing is done looking at the plan over the world: it comes on, if it was off.
        if (!com.gtnhplanner.ui.PlannerSettings.arLens()) com.gtnhplanner.ui.PlannerSettings.setArLens(true);
        INSTANCE.graph = graph;
        INSTANCE.nodeId = nodeId;
        INSTANCE.name = name == null ? "" : name;
        INSTANCE.machine = machine;
        INSTANCE.needs = needs == null ? StructureGhosts.Needs.NONE : needs;
        INSTANCE.max = 1;
        INSTANCE.placed = 0;
        INSTANCE.turn = 0;
        INSTANCE.size = 0;
        INSTANCE.moving = null;
        INSTANCE.starting = true;
        INSTANCE.finishing = false;
    }

    public static boolean active() {
        return INSTANCE.graph != null && !INSTANCE.starting;
    }

    /** The machine of the card being placed, for its ghost. */
    @Nullable
    static ItemStack machine() {
        return INSTANCE.machine;
    }

    /** The placement picked up to move, while it is: it shows where it goes, not where it was. Else null. */
    @Nullable
    static int[] moving() {
        return active() ? INSTANCE.moving : null;
    }

    /**
     * Where the machine in hand would go now, as a placement {dim, x, y, z, facing, size}, or null when the crosshair
     * is
     * on no block.
     */
    @Nullable
    static int[] preview() {
        final BlockHitResult hit = active() ? aim() : null;
        if (hit == null) return null;
        final int[] at = spot(hit);
        return WorldLinks.link(dimension(), at[0], at[1], at[2], facing(), INSTANCE.size);
    }

    /**
     * Whether putting it down takes the card off where it was: moving one placement takes that one, the first of a
     * card's placements all of them.
     */
    static boolean replacing() {
        return INSTANCE.moving != null || INSTANCE.placed == 0;
    }

    /** What the card being placed asks of its structure. */
    static StructureGhosts.Needs needs() {
        return INSTANCE.needs;
    }

    /** The size the structure being placed is set to: 0 for as its recipe needs. */
    static int size() {
        return INSTANCE.size;
    }

    /** The structure being placed, once its ghost is built; null for a single block. */
    @Nullable
    static StructureGhosts.Ghost ghost() {
        return StructureGhosts.peek(INSTANCE.machine, INSTANCE.needs, INSTANCE.size);
    }

    /** How far the crosshair reaches when placing: past the game's reach, to stand back from a big structure. */
    private static final double REACH = 48;

    private static int dimension() {
        return World.Provider.dimensionId(Minecraft.getInstance().level);
    }

    /**
     * The block face under the crosshair, as far as placing reaches, or null. The plan's placed machines count as
     * blocks: placing builds against their ghosts as against real blocks, so the next machine can go on top of or
     * beside the last.
     */
    @Nullable
    static BlockHitResult aim() {
        final Minecraft mc = Minecraft.getInstance();
        final Entity eye = mc.getCameraEntity();
        if (eye == null || mc.level == null) return null;
        final HitResult hit = eye.pick(REACH, 1f, false);
        BlockHitResult best = hit instanceof final BlockHitResult b && hit.getType() == HitResult.Type.BLOCK ? b
            : null;
        final Graph g = INSTANCE.graph;
        if (g == null) return best;
        final Vec3 from = eye.getEyePosition(1f), dir = eye.getViewVector(1f);
        double limit = best == null ? REACH : best.getLocation()
            .distanceTo(from);
        final Node inHand = node();
        for (final WorldIndex.Entry e : WorldIndex.along(dimension(), from, dir, limit)) {
            if (e.graph != g || e.node == inHand && hidden(e.link)) continue;
            final double[] box = e.box;
            final double[] face = WorldLinks.enterFace(from, dir, box);
            if (face == null || face[0] >= limit) continue;
            limit = face[0];
            best = onFace(from, dir, face, box);
        }
        return best;
    }

    /**
     * Whether one of the in-hand card's own placements is gone while it is in hand: the one being moved, or all of
     * them before its first placing.
     */
    static boolean hidden(final int[] l) {
        final int[] m = INSTANCE.moving;
        return m != null ? l[1] == m[1] && l[2] == m[2] && l[3] == m[3] : replacing();
    }

    /** A ray's hit on a face of a placed machine's box, as the game reports a block's: the block inside that face. */
    private static BlockHitResult onFace(final Vec3 from, final Vec3 dir, final double[] face, final double[] box) {
        final double t = face[0];
        final int side = (int) face[1];
        final double px = from.x + dir.x * t, py = from.y + dir.y * t, pz = from.z + dir.z * t;
        final int x = side == 4 ? (int) box[0] : side == 5 ? (int) box[3] - 1 : inside(px, box[0], box[3]);
        final int y = side == 0 ? (int) box[1] : side == 1 ? (int) box[4] - 1 : inside(py, box[1], box[4]);
        final int z = side == 2 ? (int) box[2] : side == 3 ? (int) box[5] - 1 : inside(pz, box[2], box[5]);
        return new BlockHitResult(new Vec3(px, py, pz), Direction.from3DDataValue(side), new BlockPos(x, y, z), false);
    }

    private static int inside(final double v, final double lo, final double hi) {
        return (int) Math.max(lo, Math.min(hi - 1, Math.floor(v)));
    }

    /**
     * Where the machine being placed would go for a block face hit: on the spot in front of it, or, for a multiblock,
     * its controller as high above that spot as stands the structure's bottom on it.
     */
    static int[] spot(final BlockHitResult hit) {
        final int[] at = WorldLinks.inFront(hit);
        at[1] += StructureGhosts.lift(INSTANCE.machine, INSTANCE.needs, INSTANCE.size);
        return at;
    }

    /**
     * The way the machine being placed would face: its front toward the player (a moved one as it faced), turned by R.
     */
    static int facing() {
        final int[] was = INSTANCE.moving;
        final Entity eye = Minecraft.getInstance()
            .getCameraEntity();
        final int base = was != null ? WorldLinks.facing(was)
            : eye == null ? 0 : WorldLinks.facingToward(eye.getYRot());
        return (base + INSTANCE.turn) & 3;
    }

    /** The card being placed, while picking. */
    @Nullable
    static Node node() {
        return WorldLinks.node(INSTANCE.graph, INSTANCE.nodeId);
    }

    private void stop() {
        graph = null;
        nodeId = null;
        machine = null;
        moving = null;
        starting = finishing = false;
    }

    /** Once a tick, at its end: the planner closes to start, Esc's pause screen gives up, R turns it. */
    public static void tick() {
        INSTANCE.onTick();
    }

    private void onTick() {
        if (graph == null) return;
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || node() == null) {
            stop();
            return;
        }
        if (starting) {
            starting = false;
            com.gtnhplanner.compat.mc.Minecraft.setScreen(null);
        } else if (finishing) stop();
        else if (com.gtnhplanner.compat.mc.Minecraft.screen() instanceof PauseScreen) {
            // Esc gives up instead of pausing.
            com.gtnhplanner.compat.mc.Minecraft.setScreen(null);
            stop();
        } else if (Planner.isPlanner(com.gtnhplanner.compat.mc.Minecraft.getMinecraft().currentScreen)) stop();
        else if (com.gtnhplanner.compat.mc.Minecraft.screen() == null && PlannerKeys.ROTATE.went()) {
            turn = (turn + 1) & 3;
            Hyb.click();
        }
    }

    /** Esc while picking gives up instead of pausing: true when the pause screen should not open. */
    public static boolean giveUp() {
        if (!active()) return false;
        INSTANCE.finishing = true;
        return true;
    }

    /**
     * At the start of a tick, before the game reads the mouse: a left-click places the card on the block and a
     * right-click gives up, and neither reaches the game while picking.
     */
    public static void startTick() {
        if (!active() || com.gtnhplanner.compat.mc.Minecraft.screen() != null) return;
        final Minecraft mc = Minecraft.getInstance();
        while (mc.options.keyAttack.consumeClick()) INSTANCE.pick();
        while (mc.options.keyUse.consumeClick()) INSTANCE.finishing = true;
        release(mc.options.keyAttack);
        release(mc.options.keyUse);
    }

    /** Lets a mouse key go, one set to toggle too: that one only lets go when pressed again. */
    private static void release(final net.minecraft.client.KeyMapping key) {
        key.setDown(false);
        if (key.isDown()) key.setDown(true);
    }

    /** The zoom keys ([ and ]) size a structure that comes in sizes. */
    static void resize(final int step) {
        final StructureGhosts.Ghost g = ghost();
        if (g == null || !g.sized()) return;
        final int next = Math.max(1, Math.min(g.sizes(), g.size() + step));
        if (next == g.size()) return;
        // Back at the size its recipe needs, it follows the recipe again.
        final StructureGhosts.Ghost auto = StructureGhosts.get(INSTANCE.machine, INSTANCE.needs, 0);
        INSTANCE.size = auto != null && auto.size() == next ? 0 : next;
        Hyb.click();
    }

    private void pick() {
        final Node node = node();
        final BlockHitResult hit = aim();
        if (finishing || node == null || hit == null) return;
        final int[] at = spot(hit);
        final int dim = dimension();
        // One of this card's machines there already: placing it again would count it twice.
        if (moving == null && placed > 0 && WorldLinks.indexOf(node, dim, at[0], at[1], at[2]) >= 0) {
            WorldView.say("One is placed there already");
            com.gtnhplanner.ui.sound.Sfx.DENY.play();
            return;
        }
        com.gtnhplanner.ui.sound.Sfx.WORLD_PLACE.play();
        if (moving != null) {
            WorldLinks.relink(graph, node, moving, WorldLinks.link(dim, at[0], at[1], at[2], facing(), size), true);
            WorldView.say("Moved " + name + " to " + at[0] + ", " + at[1] + ", " + at[2]);
            finishing = true;
            return;
        }
        // The first spot this time replaces where the card was; the rest are its other machines.
        final WorldLinks.Hit was = WorldLinks.assign(graph, node, dim, at[0], at[1], at[2], facing(), size, placed > 0);
        placed++;
        WorldView.say(
            "Placed " + name
                + (max > 1 ? " " + placed + " of " + max : "")
                + " at "
                + at[0]
                + ", "
                + at[1]
                + ", "
                + at[2]
                + (was == null || was.node() == node ? "" : ". Taken from " + WorldView.cardName(was.node())));
        if (placed >= max) finishing = true;
    }

    /** The block at a place as an item, or null. */
    @Nullable
    static ItemStack pickBlock(final int x, final int y, final int z) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        final BlockState state = mc.level.getBlockState(new BlockPos(x, y, z));
        return state.isAir() ? null : ItemStack.of(new net.minecraft.world.item.ItemStack(state.getBlock()));
    }

    // region HUD

    /** The HUD while picking: the crosshair's corners and, at the top, what is being placed and how. */
    public static void render() {
        if (!active()) return;
        final ScaledResolution sr = new ScaledResolution(null, 0, 0);
        INSTANCE.crosshair(sr);
        INSTANCE.title(sr);
    }

    /** A picking crosshair around the game's. */
    private void crosshair(final ScaledResolution sr) {
        final float cx = sr.getScaledWidth() / 2f, cy = sr.getScaledHeight() / 2f;
        final boolean onBlock = aim() != null;
        final int c = onBlock ? Hyb.GOLD : Hyb.MUTED;
        // Four corners of a square, and a dot.
        final float r = 6, l = 3;
        for (final int sx : new int[] { -1, 1 }) for (final int sy : new int[] { -1, 1 }) {
            final float x = cx + sx * r, y = cy + sy * r;
            Hyb.rect(sx < 0 ? x : x - l + 1, y, l, 1, c);
            Hyb.rect(x, sy < 0 ? y : y - l + 1, 1, l, c);
        }
        Hyb.rect(cx - 0.5f, cy - 0.5f, 1, 1, c);
    }

    /** What is being placed and how, at the top of the screen. */
    private void title(final ScaledResolution sr) {
        final StructureGhosts.Ghost g = ghost();
        final String title = (moving != null ? "Move " : "Place ") + name
            + (max > 1 ? ": " + (placed + 1) + " of " + max : "")
            + (g == null ? "" : "   " + dimensions(g));
        final String turns = PlannerKeys.label(PlannerKeys.ROTATE) + " turns it";
        final String how = placed > 0 ? "Click for the next one. " + turns + ". Right-click or Esc to stop here."
            : "Click a block face to place it there. " + turns
                + (g != null && g.sized() ? ", " + PlannerKeys.label(PlannerKeys.ZOOM_OUT)
                    + " "
                    + PlannerKeys.label(PlannerKeys.ZOOM_IN)
                    + " sizes it" : "")
                + ". Right-click or Esc to cancel.";
        final int w = Math.max(Hyb.width(title) + 22, Hyb.width(how)) + 12, h = 29;
        final float x = (sr.getScaledWidth() - w) / 2f, y = 6;
        titleAt = new int[] { (int) x - 1, (int) y - 1, w + 2, h + 2 };
        Hyb.rect(x - 1, y - 1, w + 2, h + 2, Hyb.FRAME);
        Hyb.rect(x, y, w, h, 0xE0141414);
        if (machine != null) Hyb.item(machine, x + 5, y + 3, 12, 0);
        GL11.glDisable(GL11.GL_LIGHTING);
        Hyb.text(title, x + (machine != null ? 21 : 6), y + 5, Hyb.GOLD);
        Hyb.text(how, x + 6, y + 17, Hyb.MUTED);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    @Nullable
    private static int[] titleAt;

    /** Where the title is drawn {x, y, w, h} while placing, or null: the note and the cards keep out of its way. */
    @Nullable
    static int[] titleBounds() {
        return active() ? titleAt : null;
    }

    /** A structure's size in blocks, across, high and deep as it faces you: "3 x 7 x 3". */
    static String dimensions(final StructureGhosts.Ghost g) {
        return (g.maxX() - g.minX() + 1) + " x " + (g.maxY() - g.minY() + 1) + " x " + (g.maxZ() - g.minZ() + 1);
    }

    // endregion
}
