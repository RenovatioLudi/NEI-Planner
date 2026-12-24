package com.gtnhplanner.ui.library;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.annotation.Nullable;

import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.data.flowchart.Graph;
import com.gtnhplanner.data.flowchart.Plan;
import com.gtnhplanner.data.flowchart.Tasks;
import com.gtnhplanner.mui.api.UpOrDown;
import com.gtnhplanner.mui.api.widget.Interactable;
import com.gtnhplanner.mui.drawable.Stencil;
import com.gtnhplanner.mui.screen.viewport.ModularGuiContext;
import com.gtnhplanner.mui.theme.WidgetThemeEntry;
import com.gtnhplanner.mui.value.StringValue;
import com.gtnhplanner.mui.widget.ParentWidget;
import com.gtnhplanner.mui.widgets.textfield.TextFieldWidget;
import com.gtnhplanner.ui.BoardSession;
import com.gtnhplanner.ui.Resources;
import com.gtnhplanner.ui.popup.PickList;
import com.gtnhplanner.ui.popup.Popup;
import com.gtnhplanner.ui.popup.TextPopup;
import com.gtnhplanner.ui.popup.Tip;
import com.gtnhplanner.ui.theme.Hyb;
import com.gtnhplanner.ui.theme.ScrollBar;

/**
 * My plans: every plan kept, open in a tab or not, as tiles, the most recently open first, after a tile for a new one,
 * with a search by name. It takes the board's place while it is open. The original's screen also holds the plans shared
 * with an account and the website's public setups, which this port leaves out.
 */
public final class LibraryView extends ParentWidget<LibraryView> implements Interactable {

    private static final int HEAD_H = 24, PAD = 8, GAP = 6, TILE_MIN_W = 214, TILE_H = 50;
    private static final int TILE_BG = 0xFF24262B, TILE_HOT = 0xFF2E3036, TILE_EDGE = 0xFF3A3C43;
    private static final int CYAN = 0xFF22D3EE;

    private enum Kind {
        CLOSE,
        SHELF,
        MY_TILE,
        NEW_TILE
    }

    private record Hit(Kind kind, int x0, int y0, int x1, int y1, @Nullable Object data) {

        boolean contains(final int x, final int y) {
            return x >= x0 && x < x1 && y >= y0 && y < y1;
        }
    }

    private final BoardSession session;
    private final Runnable close;
    private final TextFieldWidget searchField;
    private String searchText = "";
    private int scroll, contentH;
    private final ScrollBar bar = new ScrollBar();
    private final List<Hit> hits = new ArrayList<>(), lastHits = new ArrayList<>();
    /** Game stacks for the plans' faces, looked up once each. */
    private final Map<String, Object> icons = new HashMap<>();
    /** Tips wait until the mouse has rested on their thing a moment. */
    private final Tip.Wait tipWait = new Tip.Wait();

    /**
     * @param close      back to the board
     * @param showOpened back to the board, showing a plan just opened from here (the original's online setups)
     */
    public LibraryView(final BoardSession session, final Runnable close, final Runnable showOpened) {
        this.session = session;
        this.close = close;
        searchField = new TextFieldWidget()
            .value(new StringValue.Dynamic(() -> searchText, s -> searchText = s == null ? "" : s))
            .hintText("Find a plan");
        child(searchField);
    }

    /**
     * The GUI rectangle {x, y, w, h} of a part, for the tour: "search" its search field, "shelf:mine" the shelf's key,
     * "tile:N" the Nth plan tile in view (from 0), "all" the whole view; null when not showing.
     */
    public int[] partRect(final String id) {
        final com.gtnhplanner.mui.widget.sizer.Area a = getArea();
        if ("all".equals(id)) return new int[] { a.x, a.y, a.width, a.height };
        if ("search".equals(id)) {
            final com.gtnhplanner.mui.widget.sizer.Area f = searchField.getArea();
            return new int[] { f.x, f.y, f.width, f.height };
        }
        int n = id.startsWith("tile:") ? Integer.parseInt(id.substring(5)) : -1;
        for (final Hit h : lastHits) {
            final boolean shelf = "shelf:mine".equals(id) && h.kind() == Kind.SHELF;
            if (shelf || n >= 0 && h.kind() == Kind.MY_TILE && n-- == 0) {
                return new int[] { a.x + h.x0(), a.y + h.y0(), h.x1() - h.x0(), h.y1() - h.y0() };
            }
        }
        return null;
    }

    /** Opens on My plans. */
    public void showMine() {}

    /** The original opens on the website's public setups here; this port has only My plans. */
    public void showPublic() {}

    /** The original searches the website for setups making a resource; there is no website here. */
    public void showMaking(final String key, final String label) {}

    public void opened() {
        icons.clear();
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        final String live = searchField.getText();
        if (live == null) return;
        if (!live.equals(searchText)) scroll = 0;
        searchText = live;
    }

    // region Layout

    private int gridRight() {
        return getArea().width - PAD;
    }

    private int columns() {
        final int w = gridRight() - PAD;
        return Math.max(1, (w + GAP) / (TILE_MIN_W + GAP));
    }

    private int tileW() {
        final int cols = columns();
        return (gridRight() - PAD - (cols - 1) * GAP) / cols;
    }

    // endregion

    // region Drawing

    @Override
    public void draw(final ModularGuiContext context, final WidgetThemeEntry<?> widgetTheme) {
        hits.clear();
        final int w = getArea().width, h = getArea().height;
        final float z = context.getCurrentDrawingZ();
        Hyb.rect(0, 0, w, h, Hyb.CANVAS);
        final Hit hover = hitAt(lastHits);
        drawHeader(w, hover);
        final int top = HEAD_H + 4;
        Stencil.apply(0, top, gridRight() + PAD, h - top, context);
        drawMine(top, h, z, hover);
        Stencil.remove();
        lastHits.clear();
        lastHits.addAll(hits);
    }

    @Override
    public void drawOverlay(final ModularGuiContext context, final WidgetThemeEntry<?> widgetTheme) {
        super.drawOverlay(context, widgetTheme);
        final Hit hover = hitAt(lastHits);
        if (!tipWait.ready(hover)) return;
        final List<String> lines = tip(hover);
        if (lines.isEmpty()) return;
        final Tip tip = Tip.ofLines(lines);
        if (tip != null) tip.drawNear(localX(), localY(), getArea().width, getArea().height);
    }

    private void drawHeader(final int w, final Hit hover) {
        Hyb.rect(0, 0, w, HEAD_H, 0xFF2A2D33);
        Hyb.rect(0, HEAD_H - 1, w, 1, Hyb.RING);
        final int x = shelfTab(
            PAD,
            "MY PLANS",
            Integer.toString(
                Plan.getInstance()
                    .getGraphs()
                    .size()),
            hover) + 12;
        final int right = closeKey(w - PAD, 4, hover) - 8;
        searchField.pos(x, 5)
            .size(Math.max(80, Math.min(240, right - x)), 14);
    }

    private int closeKey(final int right, final int y, final Hit hover) {
        final int x = right - 16;
        final boolean hot = hover != null && hover.kind() == Kind.CLOSE;
        Hyb.bevel(x, y, 16, 16, hot ? Hyb.KEY_HOVER : Hyb.KEY, Hyb.KEY_HI, Hyb.KEY_LO, 0, 1);
        Hyb.textCentered("x", x + 8.5f, y + 4, Hyb.INK);
        hits.add(new Hit(Kind.CLOSE, x, y, right, y + 16, null));
        return x;
    }

    /** The header's shelf: its name and count, underlined in cyan. */
    private int shelfTab(final int x, final String label, final String count, final Hit hover) {
        Hyb.text(label, x, 8, Hyb.INK);
        int end = x + Hyb.width(label) + 5;
        final int cw = Hyb.width(count) + 6;
        Hyb.rect(end, 7, cw, 10, 0xFF353942);
        Hyb.text(count, end + 3, 8, 0xFFA3A3A3);
        end += cw;
        Hyb.rect(x, HEAD_H - 3, end - x, 2, CYAN);
        hits.add(new Hit(Kind.SHELF, x - 2, 0, end + 2, HEAD_H, null));
        return end;
    }

    private void drawMine(final int top, final int h, final float z, final Hit hover) {
        final Plan plan = Plan.getInstance();
        final List<Graph> graphs = plan.getGraphs();
        final String f = searchText.trim()
            .toLowerCase(Locale.ROOT);
        final List<Integer> shown = new ArrayList<>();
        for (final int i : plan.byRecency()) {
            if (f.isEmpty() || graphs.get(i)
                .getName()
                .toLowerCase(Locale.ROOT)
                .contains(f)) shown.add(i);
        }
        final int cols = columns(), tw = tileW(), y0 = top + PAD - scroll;
        int n = 0;
        if (f.isEmpty()) {
            newTile(PAD, y0, tw, hover);
            n = 1;
        }
        for (final int slot : shown) {
            final int tx = PAD + n % cols * (tw + GAP), ty = y0 + n / cols * (TILE_H + GAP);
            if (ty + TILE_H >= top && ty <= h) planTile(slot, graphs.get(slot), tx, ty, tw, z, hover);
            n++;
        }
        if (n == 0) Hyb
            .textCentered("No plan by that name.", (PAD + gridRight()) / 2f, top + (h - top) / 2f, Hyb.MUTED);
        contentH = (n + cols - 1) / cols * (TILE_H + GAP) + PAD;
        final int visible = h - top, max = Math.max(0, contentH - visible);
        if (scroll > max) scroll = max;
        scroll = bar
            .draw(gridRight() + PAD, top, visible, contentH, scroll, isHovering() && bar.contains(localX(), localY()));
    }

    private void newTile(final int x, final int y, final int w, final Hit hover) {
        final boolean hot = hover != null && hover.kind() == Kind.NEW_TILE;
        Hyb.dashed(x, y, w, TILE_H, hot ? CYAN : 0xFF4A4C54, 4, 3);
        if (hot) Hyb.rect(x + 1, y + 1, w - 2, TILE_H - 2, 0x1422D3EE);
        Hyb.textCentered("+ New plan", x + w / 2f, y + TILE_H / 2f - 4, hot ? CYAN : 0xFF9FD9E6);
        hits.add(new Hit(Kind.NEW_TILE, x, y, x + w, y + TILE_H, null));
    }

    /** A plan of yours: what it makes, its name, how big it is, and when it was last open. */
    private void planTile(final int slot, final Graph g, final int x, final int y, final int w, final float z,
        final Hit hover) {
        final boolean hot = hover != null && hover.kind() == Kind.MY_TILE && Integer.valueOf(slot)
            .equals(hover.data());
        final boolean current = slot == session.activeSlot();
        Hyb.rect(x + 3, y + 3, w, TILE_H, 0x66000000);
        Hyb.rect(x, y, w, TILE_H, current ? CYAN : hot ? Hyb.RING : TILE_EDGE);
        Hyb.rect(x + 1, y + 1, w - 2, TILE_H - 2, hot || current ? TILE_HOT : TILE_BG);
        face(g, x + 5, y + 5, 24, z);
        final boolean tasks = Tasks.TASKS.equals(g.getPrimaryView());
        if (tasks) Hyb.rect(x + 1, y + 1, w - 2, TILE_H - 2, com.gtnhplanner.ui.task.TaskLook.TINT_FAINT);
        final int nameX = x + 34 + (tasks ? com.gtnhplanner.ui.task.TaskLook.ICON_W + 3 : 0);
        if (tasks) com.gtnhplanner.ui.task.TaskLook.checklist(x + 34, y + 6, com.gtnhplanner.ui.task.TaskLook.TINT);
        int nameRight = x + w - 6;
        if (g.isOpen()) {
            final String chip = current ? "SHOWING" : "OPEN";
            final int cw = Hyb.width(chip) + 6;
            nameRight -= cw + 4;
            Hyb.rect(nameRight + 4, y + 5, cw, 10, current ? 0xFF1E4A52 : 0xFF353942);
            Hyb.text(chip, nameRight + 7, y + 6, current ? CYAN : 0xFFA3A3A3);
        }
        Hyb.text(Hyb.fit(g.getName(), nameRight - nameX), nameX, y + 6, 0xFFFFFFFF);
        final int cards = g.getNodes()
            .size(), drawers = g.getDrawers()
                .size();
        final int count = g.tasks.size();
        final String size = tasks ? count + (count == 1 ? " task" : " tasks")
            : cards + (cards == 1 ? " card" : " cards") + " · " + drawers + (drawers == 1 ? " drawer" : " drawers");
        Hyb.text(Hyb.fit(size, x + w - 6 - (x + 34)), x + 34, y + 17, 0xFF8A8C94);
        final String when = g.getLastOpen() > 0 ? "last open " + agoMs(g.getLastOpen()) : "not opened yet";
        Hyb.text(when, x + 6, y + TILE_H - 13, Hyb.MUTED);
        hits.add(new Hit(Kind.MY_TILE, x, y, x + w, y + TILE_H, slot));
    }

    /** A plan's face in the game's own item or fluid, else a quiet placeholder. */
    private void face(final Graph g, final int x, final int y, final int size, final float z) {
        final String key = Resources.faceKey(g);
        final Object stack = key == null || key.isEmpty() ? null
            : icons.computeIfAbsent(key, k -> Resources.isFluid(k) ? Resources.fluid(k) : Resources.item(k));
        if (stack instanceof final ItemStack item) Hyb.icon(item, null, x, y, size, z);
        else if (stack instanceof final FluidStack fluid) Hyb.icon(null, fluid, x, y, size, z);
        else {
            Hyb.rect(x, y, size, size, 0xFF1B1D21);
            final int c = 0xFF4A4C54, m = size / 4;
            Hyb.rect(x + m, y + m, size / 5, size / 5, c);
            Hyb.rect(x + size - m - size / 5, y + size - m - size / 5, size / 5, size / 5, c);
        }
    }

    // endregion

    // region Input

    @Override
    public Result onMousePressed(final int mouseButton) {
        if (mouseButton == 0 && isHovering() && bar.contains(localX(), localY())) {
            scroll = bar.press(localY(), scroll);
            return Result.SUCCESS;
        }
        final Hit hit = hitAt(lastHits);
        if (hit == null) return Result.IGNORE;
        if (mouseButton == 1 && hit.kind() == Kind.MY_TILE) {
            Hyb.click();
            planMenu((Integer) hit.data(), hit);
            return Result.SUCCESS;
        }
        if (mouseButton != 0) return Result.SUCCESS;
        Hyb.click();
        switch (hit.kind()) {
            case CLOSE -> close.run();
            case MY_TILE -> openPlan((Integer) hit.data());
            case NEW_TILE -> {
                session.addSlot();
                close.run();
            }
            case SHELF -> {}
        }
        return Result.SUCCESS;
    }

    /** Opens one of your plans in a tab, back on the board. */
    private void openPlan(final int slot) {
        session.switchSlot(slot);
        close.run();
    }

    private void planMenu(final int slot, final Hit hit) {
        final Graph g = Plan.getInstance()
            .getGraphs()
            .get(slot);
        final int sx = getArea().x + hit.x0() + 8, sy = getArea().y + hit.y0() + 20;
        final List<PickList.Entry> rows = new ArrayList<>();
        rows.add(PickList.Entry.of("Open", () -> openPlan(slot)));
        rows.add(
            PickList.Entry.of(
                "Rename",
                () -> Popup.open(
                    getPanel(),
                    TextPopup.create("Plan name", g.getName(), name -> session.renameSlot(slot, name)),
                    sx,
                    sy)));
        rows.add(
            new PickList.Entry(
                null,
                "Copy plan code",
                "to paste or share",
                Hyb.INK,
                false,
                () -> session.copyPlan(slot)));
        rows.add(PickList.Entry.of("Make a copy", () -> {
            session.copySlot(slot);
            close.run();
        }));
        rows.add(
            new PickList.Entry(
                null,
                "Delete plan",
                "",
                Hyb.RED_INK,
                false,
                () -> session.confirmDelete(slot, getPanel(), sx, sy)));
        Popup.open(getPanel(), PickList.popup("gtnhplanner_my_plan", null, rows, false, 150), sx, sy);
    }

    /** Esc goes straight back to the board: there is no pane to close first. */
    public boolean escape() {
        return false;
    }

    @Override
    public void onMouseDrag(final int mouseButton, final long timeSinceClick) {
        if (bar.dragging()) scroll = bar.drag(localY());
    }

    @Override
    public boolean onMouseRelease(final int mouseButton) {
        return bar.release();
    }

    @Override
    public boolean onMouseScroll(final UpOrDown direction, final int amount) {
        final Hit hit = hitAt(lastHits);
        if (hit != null && hit.y1() <= HEAD_H) return true;
        scroll = Math.max(0, scroll + (direction == UpOrDown.UP ? -1 : 1) * (TILE_H + GAP));
        return true;
    }

    private List<String> tip(final Hit hit) {
        return switch (hit.kind()) {
            case CLOSE -> List.of("Back to the board (Esc)");
            case SHELF -> List.of("My plans: every plan of yours, open or closed");
            case MY_TILE -> List.of(
                Plan.getInstance()
                    .getGraphs()
                    .get((Integer) hit.data())
                    .getName(),
                "§7Right-click to rename, copy or delete");
            case NEW_TILE -> List.of("New plan");
        };
    }

    // endregion

    // region Helpers

    @Nullable
    private Hit hitAt(final List<Hit> from) {
        if (!isHovering()) return null;
        final int x = localX(), y = localY();
        for (int i = from.size() - 1; i >= 0; i--) if (from.get(i)
            .contains(x, y)) return from.get(i);
        return null;
    }

    private int localX() {
        return getContext().getAbsMouseX() - getArea().x;
    }

    private int localY() {
        return getContext().getAbsMouseY() - getArea().y;
    }

    @Override
    public boolean canHover() {
        return true;
    }

    /** "5m ago" and so on, from a time in ms since the epoch. */
    private static String agoMs(final long ms) {
        final long m = Math.max(
            0,
            Duration.between(
                java.time.Instant.ofEpochMilli(ms)
                    .atOffset(java.time.ZoneOffset.UTC),
                OffsetDateTime.now())
                .toMinutes());
        if (m < 60) return m + "m ago";
        if (m < 60 * 24) return m / 60 + "h ago";
        if (m < 60 * 24 * 60) return m / (60 * 24) + "d ago";
        return m / (60 * 24 * 30) + "mo ago";
    }

    // endregion
}
