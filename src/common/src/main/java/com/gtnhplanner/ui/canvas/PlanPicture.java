package com.gtnhplanner.ui.canvas;

import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import javax.annotation.Nullable;
import javax.imageio.ImageIO;


import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.compat.gl.GL11;
import com.gtnhplanner.compat.gl.Gfx;
import com.gtnhplanner.compat.mc.WorldShot;
import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.McScreen;
import com.gtnhplanner.compat.mc.Minecraft;
import com.gtnhplanner.data.flowchart.Graph;
import com.gtnhplanner.library.PlanImage;
import com.gtnhplanner.mui.screen.viewport.ModularGuiContext;
import com.gtnhplanner.mui.widget.WidgetTree;
import com.gtnhplanner.mui.widget.sizer.Area;
import com.gtnhplanner.ui.BoardSession;
import com.gtnhplanner.ui.PlannerScale;
import com.gtnhplanner.ui.Resources;
import com.gtnhplanner.ui.card.RecipeCard;
import com.gtnhplanner.ui.theme.Fmt;
import com.gtnhplanner.ui.theme.Hyb;

/**
 * A picture of the open plan, for the Share key's Screenshot: the board as it is (nothing lit, selected or in hand) at
 * the size the plan needs, detailed or simple (the cards' zoomed-out glance view, and the names when the board shows
 * them); under it, when asked, a footer with the plan's name and what goes in and out; and a small "GTNH Planner" mark.
 *
 * GTNH draws this into a framebuffer of its own. Minecraft has no such thing for its screens from 26.1 on, so the
 * picture is drawn on the screen itself, one screenful at a time over a few frames, each read back from the finished
 * frame and put into its place, as NEI Rewrite saves its crafting tree.
 */
public final class PlanPicture {

    /** How much the cards show: everything (detailed), or the zoomed-out board's machine and count (simple). */
    public enum Detail {
        DETAILED,
        SIMPLE
    }

    /** What the picture shows: its detail, and whether its footer gives the plan's name and what goes in and out. */
    public record Options(Detail detail, boolean name, boolean flows) {}

    /** The board's zoom for each detail: full size, and well inside the cards' glance view. */
    private static final float FULL_ZOOM = 1f, OUT_ZOOM = 0.4f;
    /** Room round the plan, in board units. */
    private static final int MARGIN = 40;
    /** The largest picture: a side, and pixels in all. A big plan gets fewer pixels first, then a smaller board. */
    private static final int MAX_SIDE = 8192;
    private static final long MAX_PIXELS = 40_000_000L;
    /** The narrowest picture, in GUI units: a small plan's, and wider with a footer so its panels have room. */
    private static final int MIN_WIDTH = 240, MIN_WIDTH_FOOTER = 480;
    /** Frames a screenful is shown before it is read, so that what it shows is laid out and finished. */
    private static final int SETTLE = 2;

    private static boolean drawing;

    private PlanPicture() {}

    /** Whether the board is drawing into a picture now: it then draws as it is, nothing lit, moving or selected. */
    public static boolean drawing() {
        return drawing;
    }

    // region Taking it

    private record Job(BoardCanvas canvas, Options options, Consumer<BufferedImage> done, Consumer<String> failed) {}

    /** A picture under way: its size, the screenfuls it takes, and how far it has got. */
    private static final class Shot {

        final Job job;
        /** Pixels to a GUI unit of the picture. */
        int scale;
        float zoom;
        /** The picture and its board, in GUI units. */
        int width, height, boardW, boardH;
        float[] bounds;
        @Nullable
        Footer footer;
        /** A screenful, in GUI units of the picture. */
        int tileW, tileH;
        int cols, rows, tile, shown;
        /** A read is on its way back. */
        boolean reading;
        /** The window it was measured on: a change ends the picture. */
        int windowW, windowH, guiScale;
        BufferedImage out;

        Shot(final Job job) {
            this.job = job;
        }
    }

    @Nullable
    private static Job queued;
    @Nullable
    private static Shot shot;

    /** Takes a picture over the next frames; {@code done} gets it, or {@code failed} why not, on the client thread. */
    public static void take(final BoardCanvas canvas, final Options options, final Consumer<BufferedImage> done,
        final Consumer<String> failed) {
        queued = new Job(canvas, options, done, failed);
        shot = null;
    }

    /** Whether a picture is being taken: the planner then takes no input but Escape. */
    public static boolean busy() {
        return queued != null || shot != null;
    }

    /** Gives up the picture under way, if any, and says why. */
    public static void cancel(final String why) {
        final Job job = shot != null ? shot.job : queued;
        queued = null;
        shot = null;
        if (job != null) job.failed()
            .accept(why);
    }

    /**
     * Draws the next screenful over the whole screen in place of the planner; false when no picture is being taken.
     * Called where the planner would draw, in the game's GUI units.
     */
    public static boolean drawTile() {
        if (queued != null) {
            final Job job = queued;
            queued = null;
            try {
                shot = measure(job);
            } catch (final RuntimeException | OutOfMemoryError e) {
                fail(job, e);
                return false;
            }
        }
        final Shot s = shot;
        if (s == null) return false;
        final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (s.windowW != mc.getWindow()
            .getWidth() || s.windowH != mc.getWindow()
                .getHeight()
            || s.guiScale != PlannerScale.game()) {
            cancel("The window changed");
            return false;
        }
        try {
            draw(s);
        } catch (final RuntimeException | OutOfMemoryError e) {
            shot = null;
            fail(s.job, e);
            return false;
        }
        s.shown++;
        return true;
    }

    private static void fail(final Job job, final Throwable e) {
        GtnhPlanner.LOG.warn("Could not take a picture of the plan", e);
        job.failed()
            .accept(e instanceof OutOfMemoryError ? "The plan is too big for a picture" : reason(e));
    }

    /** Sizes the picture and cuts it into screenfuls. */
    private static Shot measure(final Job job) {
        final BoardSession session = job.canvas()
            .session();
        final Options o = job.options();
        final Shot s = new Shot(job);
        // Pixels per GUI unit: the board's GUI scale, so the picture looks as the board does. A plan too big for
        // that gets fewer, then (at one) a smaller board.
        s.scale = PlannerScale.board();
        s.zoom = o.detail() == Detail.DETAILED ? FULL_ZOOM : OUT_ZOOM;
        while (true) {
            // The names zoomed out are as big on screen at any zoom, so they take more of the board the smaller it is.
            s.bounds = job.canvas()
                .planBounds(s.zoom);
            if (s.bounds == null) throw new IllegalStateException("There is nothing on the board yet");
            final float worldW = s.bounds[2] - s.bounds[0] + 2 * MARGIN,
                worldH = s.bounds[3] - s.bounds[1] + 2 * MARGIN;
            s.boardW = (int) Math.ceil(worldW * s.zoom);
            s.boardH = (int) Math.ceil(worldH * s.zoom);
            s.width = Math.max(s.boardW, o.name() || o.flows() ? MIN_WIDTH_FOOTER : MIN_WIDTH);
            s.footer = o.name() || o.flows() ? new Footer(session, o, s.width) : null;
            s.height = s.boardH + (s.footer == null ? 0 : s.footer.height());
            final long pw = (long) s.width * s.scale, ph = (long) s.height * s.scale;
            if (pw <= MAX_SIDE && ph <= MAX_SIDE && pw * ph <= MAX_PIXELS) break;
            if (s.scale > 1) s.scale--;
            else {
                if (s.footer != null && s.footer.height() >= MAX_SIDE)
                    throw new IllegalStateException("The plan's footer is too tall for a picture");
                if (s.zoom < 1e-4f)
                    throw new IllegalStateException("The plan is too big for a picture");
                s.zoom *= 0.8f;
            }
        }

        // A screenful is the planner's part of the window: the recipe viewer's list keeps its own.
        final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        s.guiScale = PlannerScale.game();
        s.windowW = mc.getWindow()
            .getWidth();
        s.windowH = mc.getWindow()
            .getHeight();
        final int guiW = mc.getWindow()
            .getGuiScaledWidth(),
            guiH = mc.getWindow()
                .getGuiScaledHeight();
        final int regionW = Math.min(s.windowW, McScreen.plannerWidth(guiW) * s.guiScale);
        final int regionH = Math.min(s.windowH, (guiH - McScreen.MARGIN) * s.guiScale);
        s.tileW = regionW / s.scale;
        s.tileH = regionH / s.scale;
        if (s.tileW <= 0 || s.tileH <= 0) throw new IllegalStateException("The window is too small");
        s.cols = (s.width + s.tileW - 1) / s.tileW;
        s.rows = (s.height + s.tileH - 1) / s.tileH;
        s.out = new BufferedImage(s.width * s.scale, s.height * s.scale, BufferedImage.TYPE_INT_RGB);
        return s;
    }

    private static void draw(final Shot s) {
        final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        Gfx.nextLayer();
        Hyb.rect(
            0,
            0,
            mc.getWindow()
                .getGuiScaledWidth(),
            mc.getWindow()
                .getGuiScaledHeight(),
            Hyb.CANVAS);
        Gfx.nextLayer();

        final BoardCanvas canvas = s.job.canvas();
        final Graph g = canvas.session()
            .graph();
        final float zoomBefore = g.getZoom(), panXBefore = g.getPanX(), panYBefore = g.getPanY();
        final Area area = canvas.getArea();
        final int[] areaBefore = { area.x, area.y, area.rx, area.ry, area.width, area.height };
        final float k = s.scale / (float) s.guiScale;
        GL11.glPushMatrix();
        try {
            GL11.glScalef(k, k, 1);
            GL11.glTranslatef(-(s.tile % s.cols) * s.tileW, -(s.tile / s.cols) * s.tileH, 0);
            // The board, drawn by itself: the camera framing the plan, the canvas as big as the picture's board.
            g.setZoom(s.zoom);
            g.setPanX(-(s.bounds[0] - MARGIN) * s.zoom);
            g.setPanY(-(s.bounds[1] - MARGIN) * s.zoom);
            area.x = area.rx = (s.width - s.boardW) / 2;
            area.y = area.ry = 0;
            area.width = s.boardW;
            area.height = s.boardH;
            final ModularGuiContext context = canvas.getContext();
            context.reset();
            context.setDrawing(true);
            drawing = true;
            WidgetTree.drawAll = true;
            try {
                WidgetTree.drawTree(canvas, context);
            } finally {
                WidgetTree.drawAll = false;
                drawing = false;
                context.setDrawing(false);
            }
            // Under it the footer, and the mark: over the board's corner, or in the footer.
            Gfx.nextLayer();
            GL11.glColor4f(1, 1, 1, 1);
            if (s.footer != null) s.footer.draw(s.boardH);
            else mark(s.width, s.boardH);
        } finally {
            GL11.glPopMatrix();
            g.setZoom(zoomBefore);
            g.setPanX(panXBefore);
            g.setPanY(panYBefore);
            area.x = areaBefore[0];
            area.y = areaBefore[1];
            area.rx = areaBefore[2];
            area.ry = areaBefore[3];
            area.width = areaBefore[4];
            area.height = areaBefore[5];
        }
    }

    /**
     * Reads the screenful on the window back into the picture once it has settled. Before 26.1 this is called after the
     * screen has drawn, the frame still on the window; from 26.1 it is called before the screen draws the next frame,
     * while the window still holds the last one.
     */
    public static void capture() {
        final Shot s = shot;
        if (s == null || s.reading || s.shown < SETTLE) return;
        s.reading = true;
        WorldShot.read(image -> keep(s, image));
    }

    /** Copies a screenful's pixels to its place and moves on to the next, or hands the finished picture over. */
    private static void keep(final Shot s, final BufferedImage image) {
        if (shot != s) return;
        final int dx = s.tile % s.cols * s.tileW * s.scale, dy = s.tile / s.cols * s.tileH * s.scale;
        final int w = Math.min(Math.min(s.tileW * s.scale, s.out.getWidth() - dx), image.getWidth());
        final int h = Math.min(Math.min(s.tileH * s.scale, s.out.getHeight() - dy), image.getHeight());
        final int[] out = ((DataBufferInt) s.out.getRaster()
            .getDataBuffer()).getData();
        for (int y = 0; y < h; y++) {
            final int row = (dy + y) * s.out.getWidth() + dx;
            for (int x = 0; x < w; x++) out[row + x] = image.getRGB(x, y) & 0xFFFFFF;
        }
        s.tile++;
        s.shown = 0;
        s.reading = false;
        if (s.tile >= s.cols * s.rows) {
            shot = null;
            s.job.done()
                .accept(s.out);
        }
    }

    // endregion

    // region The mark and the footer

    private static final String MARK = "NEI Planner";

    /** The mark on the board's bottom right, small but growing with the picture so it still reads. */
    private static void mark(final int width, final int boardH) {
        final int k = Math.max(1, Math.round(Math.min(width, boardH) / 320f));
        final float x = width - (Hyb.width(MARK) + 6) * k, y = boardH - 14 * k;
        Hyb.text(MARK, x, y, k, 0x99C8CAD0, false);
    }

    /**
     * What goes under the board, as the website's export bar: a title row (the plan's icon and name large on the left;
     * its machines and power, and the mark, on the right), then what comes in and what goes out as two tinted panels
     * side by side, each its resources in even columns of icon, name and rate. Laid out at a design width, then drawn a
     * whole number of times larger, so it grows with a big picture instead of shrinking to nothing in it.
     */
    private static final class Footer {

        private static final int DESIGN = 900, PAD = 10, TITLE_H = 26, GAP = 8, INSET = 6, HEAD_H = 16, ROW_H = 18,
            COLUMN = 200, COLUMN_GAP = 14, MARK_H = 14;
        private static final int PLATE = 0xFF131417, EDGE = 0xFF2A2D33, BRAND = 0xFF22D3EE;
        private static final int IN_FILL = 0x1A000000 | Hyb.SOURCE_INK & 0xFFFFFF,
            IN_EDGE = 0x55000000 | Hyb.SOURCE_INK & 0xFFFFFF, OUT_FILL = 0x1A000000 | Hyb.PRODUCT_INK & 0xFFFFFF,
            OUT_EDGE = 0x55000000 | Hyb.PRODUCT_INK & 0xFFFFFF;

        /** One resource's row: its line in the overview and its rate as written. */
        private record Row(BoardSession.TotalLine line, String rate) {}

        /** GUI units to a design unit; the footer's width and height in design units. */
        private final int k, width, designH;
        @Nullable
        private final String name, face, summary;
        @Nullable
        private final List<Row> ins, outs;
        /** Columns in each panel, and the panels' height. */
        private final int columns, panelH;

        Footer(final BoardSession session, final Options o, final int guiWidth) {
            k = Math.max(1, guiWidth / DESIGN);
            width = guiWidth / k;
            final Graph g = session.graph();
            final BoardSession.Totals totals = session.totals();
            name = o.name() ? g.getName() : null;
            face = o.name() ? Resources.faceKey(g) : null;
            summary = o.name() ? summary(totals) : null;
            int h = PAD;
            if (name != null) h += TITLE_H;
            if (o.flows()) {
                final Fmt.RateUnit unit = session.rateUnit();
                ins = rows(totals.inputs(), unit);
                outs = rows(totals.outputs(), unit);
                final int panelW = (width - 2 * PAD - GAP) / 2;
                columns = Math.max(1, (panelW - 2 * INSET + COLUMN_GAP) / (COLUMN + COLUMN_GAP));
                final int most = Math.max(1, Math.max(ins.size(), outs.size()));
                panelH = HEAD_H + (most + columns - 1) / columns * ROW_H + INSET;
                if (name != null) h += GAP;
                h += panelH;
                // The mark goes in the title row; without one, under the panels.
                if (name == null) h += MARK_H;
            } else {
                ins = outs = null;
                columns = 1;
                panelH = 0;
            }
            designH = h + PAD;
        }

        /** Its height in GUI units. */
        int height() {
            return designH * k;
        }

        /** How many machines it takes and the power it draws, as the overview counts them. */
        private static String summary(final BoardSession.Totals totals) {
            long machines = 0;
            for (final BoardSession.MachineLine m : totals.machines())
                machines += (long) Math.ceil(m.machines() - 1e-9);
            final String count = machines + (machines == 1 ? " machine" : " machines");
            final String power = Fmt.powers(totals.drawn(), "  ·  ");
            return count + (power.isEmpty() ? "" : "  ·  " + power);
        }

        /** The resources that move, busiest first as the overview has them; none at nothing. */
        private static List<Row> rows(final List<BoardSession.TotalLine> totals, final Fmt.RateUnit unit) {
            final List<Row> rows = new ArrayList<>();
            for (final BoardSession.TotalLine t : totals) {
                if (t.amount() <= 0) continue;
                rows.add(new Row(t, Fmt.flow(t.amount(), t.key(), unit, t.isFluid())));
            }
            return rows;
        }

        void draw(final int top) {
            GL11.glPushMatrix();
            GL11.glTranslatef(0, top, 0);
            GL11.glScalef(k, k, 1);
            Hyb.rect(0, 0, width, designH, PLATE);
            Hyb.rect(0, 0, width, 1, EDGE);
            int y = PAD;
            if (name != null) {
                // On the right: the plan's size and power, the mark under them.
                final int rightW = Math.max(Hyb.width(summary), Hyb.width(MARK));
                Hyb.textRight(summary, width - PAD, y + 2, Hyb.MUTED);
                Hyb.text(MARK, width - PAD - Hyb.width(MARK), y + 14, 1f, BRAND, false);
                // On the left: the icon and the name, large.
                int x = PAD;
                if (face != null) {
                    icon(face, x, y, 24);
                    x += 30;
                }
                Hyb.text(Hyb.fit(name, (width - x - PAD - rightW - 12) / 2), x, y + 5, 2f, Hyb.INK);
                y += TITLE_H;
            }
            if (ins != null) {
                if (name != null) y += GAP;
                final int panelW = (width - 2 * PAD - GAP) / 2;
                panel("INPUTS", Hyb.SOURCE_INK, IN_FILL, IN_EDGE, ins, PAD, y, panelW, "Nothing comes in");
                panel(
                    "OUTPUTS",
                    Hyb.PRODUCT_INK,
                    OUT_FILL,
                    OUT_EDGE,
                    outs,
                    PAD + panelW + GAP,
                    y,
                    width - 2 * PAD - GAP - panelW,
                    "Nothing goes out");
                y += panelH;
                if (name == null) Hyb.text(MARK, width - PAD - Hyb.width(MARK), y + 5, 1f, BRAND, false);
            }
            GL11.glPopMatrix();
        }

        /** One side: a tinted panel, its heading, and its resources down even columns. */
        private void panel(final String head, final int ink, final int fill, final int edge, final List<Row> rows,
            final int x, final int y, final int w, final String none) {
            Hyb.rect(x, y, w, panelH, edge);
            Hyb.rect(x + 1, y + 1, w - 2, panelH - 2, PLATE);
            Hyb.rect(x + 1, y + 1, w - 2, panelH - 2, fill);
            Hyb.text(head, x + INSET, y + 5, ink);
            if (rows.isEmpty()) {
                Hyb.text(none, x + INSET, y + HEAD_H + 5, Hyb.MUTED);
                return;
            }
            final int perColumn = (rows.size() + columns - 1) / columns;
            final int columnW = (w - 2 * INSET - (columns - 1) * COLUMN_GAP) / columns;
            for (int i = 0; i < rows.size(); i++) {
                final Row r = rows.get(i);
                final int cx = x + INSET + i / perColumn * (columnW + COLUMN_GAP);
                final int ry = y + HEAD_H + i % perColumn * ROW_H;
                if (Resources.isPower(
                    r.line()
                        .key()))
                    RecipeCard.euIcon(cx, ry + 1, 16);
                else Hyb.icon(
                    r.line()
                        .item(),
                    r.line()
                        .fluid(),
                    cx,
                    ry + 1,
                    16,
                    0);
                final int rateW = Hyb.width(r.rate());
                Hyb.textRight(r.rate(), cx + columnW, ry + 5, ink);
                Hyb.text(
                    Hyb.fit(
                        r.line()
                            .label(),
                        columnW - 20 - rateW - 6),
                    cx + 20,
                    ry + 5,
                    Hyb.INK);
            }
        }

        private static void icon(final String key, final int x, final int y, final int size) {
            final FluidStack fluid = Resources.fluid(key);
            final ItemStack item = fluid == null ? Resources.item(key) : null;
            Hyb.icon(item, fluid, x, y, size, 0);
        }
    }

    // endregion

    // region Keeping it: a preview, the screenshots folder, the clipboard

    private static final ExecutorService FILES = Executors.newSingleThreadExecutor(r -> {
        final Thread t = new Thread(r, "NEI Planner pictures");
        t.setDaemon(true);
        return t;
    });

    /**
     * The picture made small to fit {@code w} by {@code h} pixels (never larger than it is), smoothly, in the
     * background; {@code done} gets it on the client thread.
     */
    public static void preview(final BufferedImage image, final int w, final int h,
        final Consumer<BufferedImage> done) {
        FILES.execute(() -> {
            final double f = Math.min(1, Math.min(w / (double) image.getWidth(), h / (double) image.getHeight()));
            final int tw = Math.max(1, (int) Math.round(image.getWidth() * f)),
                th = Math.max(1, (int) Math.round(image.getHeight() * f));
            // Halved a step at a time, then to size: one big step would skip most of the pixels.
            BufferedImage at = image;
            while (at.getWidth() / 2 >= tw && at.getHeight() / 2 >= th)
                at = scaled(at, at.getWidth() / 2, at.getHeight() / 2);
            final BufferedImage small = at.getWidth() == tw && at.getHeight() == th ? at : scaled(at, tw, th);
            onClient(() -> done.accept(small));
        });
    }

    private static BufferedImage scaled(final BufferedImage from, final int w, final int h) {
        final BufferedImage to = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        final java.awt.Graphics2D g = to.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(from, 0, 0, w, h, null);
        g.dispose();
        return to;
    }

    /**
     * Saves the picture as a PNG in the game's screenshots folder, named for the plan; {@code done} gets the file.
     * {@code plan}, the plan's JSON, goes in the picture (library/PlanImage), so Open plan file opens it as the plan;
     * null leaves it a plain picture.
     */
    public static void save(final BufferedImage image, final String planName, @Nullable final String plan,
        final Consumer<File> done, final Consumer<String> failed) {
        final File dir = new File(Minecraft.getMinecraft().mcDataDir, "screenshots");
        final String base = planName.replaceAll("[^A-Za-z0-9 _-]", "")
            .trim()
            .replace(' ', '_');
        final File file = new File(
            dir,
            (base.isEmpty() ? "plan" : base) + "_"
                + new SimpleDateFormat("yyyy-MM-dd_HH.mm.ss").format(new Date())
                + ".png");
        FILES.execute(() -> {
            try {
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("could not make " + dir);
                if (plan == null) ImageIO.write(image, "png", file);
                else java.nio.file.Files.write(file.toPath(), PlanImage.png(image, plan, Hyb.CANVAS));
                onClient(() -> done.accept(file));
            } catch (final IOException | RuntimeException e) {
                GtnhPlanner.LOG.warn("Could not save the picture of the plan", e);
                onClient(() -> failed.accept(reason(e)));
            }
        });
    }

    /**
     * Puts the picture on the clipboard, to paste into a chat; {@code plan} goes with it in its strip of pixels (a
     * clipboard keeps no PNG chunks), null for none. The game runs Java without a desktop, so this works only when a
     * mod has given it one.
     */
    public static void copy(final BufferedImage image, @Nullable final String plan, final Runnable done,
        final Consumer<String> failed) {
        if (GraphicsEnvironment.isHeadless()) {
            failed.accept("use Save");
            return;
        }
        FILES.execute(() -> {
            try {
                Toolkit.getDefaultToolkit()
                    .getSystemClipboard()
                    .setContents(
                        new Picture(plan == null ? image : PlanImage.withStrip(image, plan, Hyb.CANVAS)),
                        null);
                onClient(done);
            } catch (final RuntimeException | Error e) {
                GtnhPlanner.LOG.warn("Could not copy the picture of the plan", e);
                onClient(() -> failed.accept(reason(e)));
            }
        });
    }

    /** A picture as the clipboard takes one. */
    private record Picture(BufferedImage image) implements Transferable {

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[] { DataFlavor.imageFlavor };
        }

        @Override
        public boolean isDataFlavorSupported(final DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(final DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) throw new UnsupportedFlavorException(flavor);
            return image;
        }
    }

    // endregion

    private static String reason(final Throwable e) {
        return e.getMessage() == null ? e.getClass()
            .getSimpleName() : e.getMessage();
    }

    private static void onClient(final Runnable r) {
        net.minecraft.client.Minecraft.getInstance()
            .execute(r);
    }
}
