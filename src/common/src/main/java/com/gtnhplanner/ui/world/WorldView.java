package com.gtnhplanner.ui.world;

import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;

import com.gtnhplanner.compat.gl.GL11;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.ScaledResolution;
import com.gtnhplanner.compat.mc.World;
import com.gtnhplanner.data.flowchart.Graph;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.ui.PlannerSettings;
import com.gtnhplanner.ui.theme.Hyb;

/**
 * Cards' blocks in the world: outlined while they are being picked ({@link LinkPicker}); outlined with a beam and a
 * label for a while after "Show in the world"; and the placed block under the crosshair has its card rung on the
 * minimap. The plan over the world outlines that block itself; with it off, the world shows nothing of the plan.
 */
public final class WorldView {

    public static final WorldView INSTANCE = new WorldView();

    /** How far the crosshair looks for a linked block, in blocks: further than the arm reaches. */
    private static final double LOOK_RANGE = 64;
    private static final long SHOW_MILLIS = 30_000;

    /** The card shown with "Show in the world", until when; set from a menu, so the planner closes next tick. */
    @Nullable
    private Graph shownGraph;
    @Nullable
    private UUID shownId;
    private long shownUntil;
    private boolean closing;
    /** A line at the top of the screen for a few seconds (the shown card being somewhere else). */
    private String note = "";
    private int noteColor = Hyb.AMBER_INK;
    private long noteUntil;

    /** A line at the top of the screen for a few seconds, after an action that sends the player back to the world. */
    /** The note being shown, or null once it has gone. */
    @Nullable
    static String note() {
        return System.currentTimeMillis() < INSTANCE.noteUntil ? INSTANCE.note : null;
    }

    static int noteColor() {
        return INSTANCE.noteColor;
    }

    public static void say(final String text) {
        INSTANCE.note = text;
        INSTANCE.noteColor = Hyb.INK;
        INSTANCE.noteUntil = System.currentTimeMillis() + 4000;
    }

    /** The linked block under the crosshair and its card, found each tick. */
    @Nullable
    private WorldLinks.Hit look;
    private int lookX, lookY, lookZ;

    private WorldView() {}

    /** The placed spot under the crosshair this tick (a structure anywhere on it), or null. */
    @Nullable
    static WorldLinks.Spot looked() {
        final WorldLinks.Hit hit = INSTANCE.look;
        return hit == null ? null : new WorldLinks.Spot(hit, INSTANCE.lookX, INSTANCE.lookY, INSTANCE.lookZ, 0);
    }

    public static void clear() {
        INSTANCE.shownGraph = null;
        INSTANCE.shownId = null;
        INSTANCE.shownUntil = 0;
        INSTANCE.closing = false;
        INSTANCE.shownPlace = null;
    }

    /** Outlines a card's blocks for a while, with beams to find them by; the planner closes. */
    public static void show(final Graph graph, final UUID nodeId) {
        INSTANCE.shownGraph = graph;
        INSTANCE.shownId = nodeId;
        INSTANCE.shownPlace = null;
        INSTANCE.shownUntil = System.currentTimeMillis() + SHOW_MILLIS;
        INSTANCE.closing = true;
    }

    @Nullable
    private Node shown() {
        if (shownGraph == null || System.currentTimeMillis() > shownUntil) return null;
        return WorldLinks.node(shownGraph, shownId);
    }

    /** A task's spot shown with "Show where it is", until when. */
    @Nullable
    private com.gtnhplanner.data.flowchart.Tasks.Place shownPlace;

    /** Every open task's unticked locations in this world and dimension, looked at again each second. */
    private java.util.List<com.gtnhplanner.data.flowchart.Tasks.Place> taskPlaces = java.util.List.of();
    private int taskScan;
    private int lastDim = Integer.MIN_VALUE;

    /**
     * Outlines a task's spot for a while, with a beam to find it by and its label and distance over it; the planner
     * closes. A spot in another dimension says so instead.
     */
    public static void show(final com.gtnhplanner.data.flowchart.Tasks.Place place) {
        // Pressing Show on the spot already shown puts it away again.
        INSTANCE.shownPlace = place.equals(INSTANCE.shownPlace) ? null : place;
        INSTANCE.shownGraph = null;
        INSTANCE.closing = true;
    }

    @Nullable
    private com.gtnhplanner.data.flowchart.Tasks.Place shownPlace() {
        return shownPlace;
    }

    /** Looks through the loaded plans for the unticked locations of tasks not done, in this world and dimension. */
    private static java.util.List<com.gtnhplanner.data.flowchart.Tasks.Place> scanPlaces(final int dim) {
        final com.gtnhplanner.data.flowchart.Plan plan = com.gtnhplanner.data.flowchart.Plan.loaded();
        if (plan == null) return java.util.List.of();
        final java.util.List<com.gtnhplanner.data.flowchart.Tasks.Place> out = new java.util.ArrayList<>();
        for (final Graph g : plan.getGraphs()) {
            final java.util.Set<String> done = new java.util.HashSet<>();
            for (final com.gtnhplanner.data.flowchart.Tasks.Task t : g.tasks)
                if (t.status() == com.gtnhplanner.data.flowchart.Tasks.Status.DONE) done.add(t.id());
            for (final com.gtnhplanner.data.flowchart.Tasks.Item i : g.taskItems) {
                final com.gtnhplanner.data.flowchart.Tasks.Place p = i.place();
                if (p == null || i.done()
                    || done.contains(i.taskId())
                    || p.dim() != dim
                    || !com.gtnhplanner.ui.task.TaskThings.inThisWorld(p)) continue;
                out.add(p);
            }
        }
        return out;
    }

    /** Once a tick: the block looked at, the task spots and the planner closing for Show. */
    public static void tick() {
        INSTANCE.onTick();
    }

    private void onTick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            look = null;
            shownPlace = null;
            taskPlaces = java.util.List.of();
            return;
        }
        final int dim = World.Provider.dimensionId(mc.level);
        if (dim != lastDim) {
            lastDim = dim;
            taskScan = 0;
        }
        if (taskScan-- <= 0) {
            taskScan = 20;
            taskPlaces = PlannerSettings.taskShow() == PlannerSettings.TASK_NEVER ? java.util.List.of()
                : scanPlaces(dim);
        }
        // A spot shown with Show goes away once the player is there.
        final com.gtnhplanner.data.flowchart.Tasks.Place there = shownPlace;
        if (there != null && !closing && there.dim() == dim && WorldMarks.distance(there.x(), there.y(), there.z()) <= 4)
            shownPlace = null;
        if (closing) {
            closing = false;
            com.gtnhplanner.compat.mc.Minecraft.setScreen(null);
            final Node n = shown();
            if (n != null && WorldLinks.countIn(n, dim) == 0) {
                note = "Its blocks are in another dimension";
                noteColor = Hyb.AMBER_INK;
                noteUntil = System.currentTimeMillis() + 4000;
            }
            final com.gtnhplanner.data.flowchart.Tasks.Place p = shownPlace();
            if (p != null && p.dim() != dim) {
                note = p.dimName()
                    .isEmpty() ? "That spot is in another dimension" : "That spot is in " + p.dimName();
                noteColor = Hyb.AMBER_INK;
                noteUntil = System.currentTimeMillis() + 4000;
            }
        }
        findLook();
    }

    /** The linked block under the crosshair, further out than the arm reaches; and the minimap follows its card. */
    private void findLook() {
        final WorldLinks.Hit was = look;
        look = null;
        if (!LinkPicker.active()) {
            final WorldLinks.Spot spot = WorldLinks.onRay(LOOK_RANGE, null);
            if (spot != null) {
                look = spot.hit();
                lookX = spot.x();
                lookY = spot.y();
                lookZ = spot.z();
            }
        }
        final PlanSnapshot snap = PlanSnapshot.latest();
        if (look != null && snap != null && look.graph() == snap.graph()) Minimap.INSTANCE.focus(look.node().id);
        else if (was != null) Minimap.INSTANCE.focus(null);
    }

    /** The task spots to mark now, without the one shown. */
    private java.util.List<com.gtnhplanner.data.flowchart.Tasks.Place> spots(
        @Nullable final com.gtnhplanner.data.flowchart.Tasks.Place shown) {
        final int mode = PlannerSettings.taskShow();
        final int dim = Minecraft.getInstance().level == null ? Integer.MIN_VALUE
            : World.Provider.dimensionId(Minecraft.getInstance().level);
        final java.util.List<com.gtnhplanner.data.flowchart.Tasks.Place> spots = new java.util.ArrayList<>();
        if (mode == PlannerSettings.TASK_ALWAYS || mode == PlannerSettings.TASK_NEAR) {
            final double near = mode == PlannerSettings.TASK_NEAR ? PlannerSettings.taskDistance() : Double.MAX_VALUE;
            for (final com.gtnhplanner.data.flowchart.Tasks.Place t : taskPlaces)
                if (t.dim() == dim && !t.equals(shown) && WorldMarks.distance(t.x(), t.y(), t.z()) <= near)
                    spots.add(t);
        }
        return spots;
    }

    /** What the view marks in the world: where the card in hand would go, the card shown, task spots. */
    static void marks() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        final WorldView v = INSTANCE;
        final int dim = World.Provider.dimensionId(mc.level);
        final Node picking = LinkPicker.active() ? LinkPicker.node() : null;
        if (picking != null) {
            // Where the card would go: the machine's ghost in front of the face looked at, a multiblock standing on it.
            final net.minecraft.world.phys.BlockHitResult hit = LinkPicker.aim();
            if (hit != null) {
                final int[] at = LinkPicker.spot(hit);
                final ItemStack machine = LinkPicker.machine();
                final com.gtnhplanner.ui.gt.StructureGhosts.Needs needs = LinkPicker.needs();
                final int size = LinkPicker.size(), facing = LinkPicker.facing();
                if (machine != null)
                    WorldMarks.machineGhost(machine, needs, size, at[0], at[1], at[2], facing, false, false);
                final double[] box = WorldMarks.extent(machine, needs, size, at[0], at[1], at[2], facing);
                WorldMarks.outline(box, Hyb.LIT & 0xFFFFFF, 0.004f, 1.5f, 0.6f);
                // Which way it faces, so R's turn shows on any machine.
                WorldMarks.front(box, facing, Hyb.GOLD & 0xFFFFFF, 1f);
            }
        }
        final Node shown = v.shown();
        if (shown != null) for (final int[] l : shown.worldLinks) {
            if (l[0] != dim) continue;
            WorldMarks.outline(WorldLinks.extent(v.shownGraph, shown, l), Hyb.LIT & 0xFFFFFF, 0.004f, 2f, 0.8f);
            WorldMarks.beam(l[1], l[2], l[3], Hyb.LIT & 0xFFFFFF);
        }
        if (shown != null) {
            final String name = cardName(shown);
            for (final int[] l : shown.worldLinks) if (l[0] == dim) WorldMarks.label(name, l[1], l[2], l[3]);
        }
        final com.gtnhplanner.data.flowchart.Tasks.Place place = v.shownPlace();
        final boolean placeHere = place != null && place.dim() == dim;
        if (placeHere) spot(place, true);
        for (final com.gtnhplanner.data.flowchart.Tasks.Place t : v.spots(place)) spot(t, false);
    }

    /**
     * A task's location: outlined, with a beam and its name unless the settings turn them off (a shown one keeps both).
     */
    private static void spot(final com.gtnhplanner.data.flowchart.Tasks.Place place, final boolean shown) {
        final double[] box = { place.x(), place.y(), place.z(), place.x() + 1, place.y() + 1, place.z() + 1 };
        WorldMarks.outline(box, Hyb.SELECTION & 0xFFFFFF, 0.004f, 2f, 0.8f);
        // No beam while standing in it: it would wash the whole view in its colour.
        if ((shown || PlannerSettings.taskBeam()) && WorldMarks.distance(place.x(), place.y(), place.z()) > 4)
            WorldMarks.beam(place.x(), place.y(), place.z(), Hyb.SELECTION & 0xFFFFFF);
        if (shown || PlannerSettings.taskLabel()) WorldMarks.label(
            place.label() != null ? place.label() : place.x() + " " + place.y() + " " + place.z(),
            place.x(),
            place.y(),
            place.z());
    }

    /** A card's machine name as the board shows it (its snapshot's), else its node's. */
    static String cardName(final Node node) {
        final PlanSnapshot snap = PlanSnapshot.latest();
        final PlanSnapshot.Card card = snap == null ? null : snap.cardOf(node.id);
        if (card != null && card.name() != null) return card.name();
        if (node.isPower()) {
            // Its source's name ("Fluid Tank"), never its id.
            final com.gtnhplanner.power.PowerSource source = com.gtnhplanner.power.PowerRegistry.get(node.powerSource);
            return source != null ? source.name() : node.powerSource;
        }
        // A card of a plan not open since: its machine is saved as an item key.
        if (node.machineName != null && node.machineName.startsWith("item:")) {
            final ItemStack machine = com.gtnhplanner.ui.Resources.item(node.machineName);
            if (machine != null) return machine.getDisplayName();
        }
        return node.machineName != null ? node.machineName : "Machine";
    }

    /** On the HUD: at the top of the screen, a passing note. */
    public static void render() {
        INSTANCE.overlay();
    }

    private void overlay() {
        final ScaledResolution sr = new ScaledResolution(null, 0, 0);
        final float cx = sr.getScaledWidth() / 2f;
        // While the keys strip shows, the note is its last line instead (unless too long for it); while placing, it
        // goes under the title.
        if (System.currentTimeMillis() < noteUntil && (!PlacementKeys.stripShown() || PlacementKeys.noteAtTop())) {
            final int[] title = LinkPicker.titleBounds();
            final float y = title == null ? 6 : title[1] + title[3] + 3;
            Hyb.rect(cx - Hyb.width(note) / 2f - 4, y, Hyb.width(note) + 8, 13, 0xE0141414);
            Hyb.textCentered(note, cx, y + 3, noteColor);
        }
        GL11.glColor4f(1, 1, 1, 1);
    }
}
