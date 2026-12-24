package com.gtnhplanner.mui.widget;

import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;

import com.gtnhplanner.mui.api.drawable.IDrawable;
import com.gtnhplanner.mui.api.layout.IViewportStack;
import com.gtnhplanner.mui.api.widget.IWidget;
import com.gtnhplanner.mui.screen.ModularPanel;
import com.gtnhplanner.mui.screen.ModularScreen;
import com.gtnhplanner.mui.screen.viewport.ModularGuiContext;
import com.gtnhplanner.mui.theme.WidgetThemeEntry;
import com.gtnhplanner.mui.widget.sizer.Area;
import com.gtnhplanner.mui.widget.sizer.Unit;

/**
 * A widget: a box laid out by the sizing calls, drawn in its own coordinates. The calls are ModularUI's; only what the
 * planner uses is here.
 */
@SuppressWarnings("unchecked")
public class Widget<W extends Widget<W>> implements IWidget {

    private final Area area = new Area();
    private IWidget parent;
    private boolean valid;
    private boolean enabled = true;
    private String name;
    private IDrawable overlay, background, hoverBackground;

    // Sizing: a pixel length or supplier where set, else derived.
    IntSupplier left, top, right, bottom, width, height;
    float widthRel = -1, heightRel = -1;
    DoubleSupplier widthRelOffset;
    boolean expanded;
    int marginLeft, marginTop, marginRight, marginBottom;

    protected W self() {
        return (W) this;
    }

    public W pos(final int x, final int y) {
        return left(x).top(y);
    }

    public W size(final int w, final int h) {
        return width(w).height(h);
    }

    public W size(final int s) {
        return size(s, s);
    }

    public W width(final int w) {
        width = () -> w;
        widthRel = -1;
        return self();
    }

    public W width(final IntSupplier w, final Unit.Measure unit) {
        width = w;
        widthRel = -1;
        return self();
    }

    public W height(final int h) {
        height = () -> h;
        heightRel = -1;
        return self();
    }

    public W height(final IntSupplier h, final Unit.Measure unit) {
        height = h;
        heightRel = -1;
        return self();
    }

    public W left(final int v) {
        left = () -> v;
        return self();
    }

    public W left(final IntSupplier v, final Unit.Measure unit) {
        left = v;
        return self();
    }

    public W top(final int v) {
        top = () -> v;
        return self();
    }

    public W top(final IntSupplier v, final Unit.Measure unit) {
        top = v;
        return self();
    }

    public W right(final int v) {
        right = () -> v;
        return self();
    }

    public W bottom(final int v) {
        bottom = () -> v;
        return self();
    }

    public W widthRel(final float rel) {
        widthRel = rel;
        width = null;
        return self();
    }

    public W heightRel(final float rel) {
        heightRel = rel;
        height = null;
        return self();
    }

    /** A width that is a share of the parent's, worked out each layout. */
    public W widthRelOffset(final DoubleSupplier rel, final int offset) {
        widthRelOffset = rel;
        width = null;
        widthRel = -1;
        return self();
    }

    public W full() {
        left(0).top(0);
        return widthRel(1f).heightRel(1f);
    }

    public W expanded() {
        expanded = true;
        return self();
    }

    public boolean isExpandedWidget() {
        return expanded;
    }

    public W marginBottom(final int m) {
        marginBottom = m;
        return self();
    }

    public W name(final String name) {
        this.name = name;
        return self();
    }

    /** Whether the widget was given a background or an overlay to draw. */
    protected boolean hasLook() {
        return background != null || hoverBackground != null || overlay != null;
    }

    public W overlay(final IDrawable overlay) {
        this.overlay = overlay;
        return self();
    }

    public W hoverBackground(final IDrawable drawable) {
        this.hoverBackground = drawable;
        return self();
    }

    public W background(final IDrawable background) {
        this.background = background;
        return self();
    }

    @Override
    public String getName() {
        return name;
    }

    public W setEnabled(final boolean enabled) {
        this.enabled = enabled;
        return self();
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public Area getArea() {
        return area;
    }

    @Override
    public IWidget getParent() {
        return parent;
    }

    @Override
    public boolean isValid() {
        return valid;
    }

    @Override
    public ModularPanel getPanel() {
        for (IWidget w = this; w != null; w = w.getParent()) if (w instanceof final ModularPanel p) return p;
        return null;
    }

    @Override
    public ModularScreen getScreen() {
        final ModularPanel panel = getPanel();
        return panel == null ? null : panel.screen();
    }

    @Override
    public ModularGuiContext getContext() {
        final ModularScreen screen = getScreen();
        return screen == null ? null : screen.getContext();
    }

    @Override
    public List<IWidget> getChildren() {
        return List.of();
    }

    public boolean isFocused() {
        final ModularGuiContext context = getContext();
        return context != null && context.isFocused(this);
    }

    public boolean isHovering() {
        final ModularGuiContext context = getContext();
        return context != null && context.isHovered(this);
    }

    public boolean isBelowMouse() {
        final ModularGuiContext context = getContext();
        return context != null && context.isBelowMouse(this);
    }

    @Override
    public boolean canHover() {
        return true;
    }

    @Override
    public boolean isInside(final IViewportStack stack, final int mx, final int my, final boolean transform) {
        final int x = transform ? stack.unTransformX(mx, my) : mx;
        final int y = transform ? stack.unTransformY(mx, my) : my;
        return x >= 0 && y >= 0 && x < area.width && y < area.height;
    }

    private java.util.function.Consumer<W> updateListener;

    public W onUpdateListener(final java.util.function.Consumer<W> listener) {
        updateListener = listener;
        return self();
    }

    /** {@code merge}: keep the listener already there and run both. */
    public W onUpdateListener(final java.util.function.Consumer<W> listener, final boolean merge) {
        final java.util.function.Consumer<W> before = updateListener;
        updateListener = merge && before != null ? before.andThen(listener) : listener;
        return self();
    }

    public void onInit() {}

    public void onUpdate() {
        if (updateListener != null) updateListener.accept(self());
    }

    public void dispose() {
        valid = false;
        parent = null;
    }

    /** Joins the tree under {@code parent}. */
    public void initialise(final IWidget parent) {
        this.parent = parent;
        valid = true;
        onInit();
    }

    public void drawBackground(final ModularGuiContext context, final WidgetThemeEntry<?> widgetTheme) {
        final IDrawable under = hoverBackground != null && isHovering() ? hoverBackground : background;
        if (under != null) under.draw(context, 0, 0, area.width, area.height, widgetTheme);
    }

    public void draw(final ModularGuiContext context, final WidgetThemeEntry<?> widgetTheme) {}

    public void drawOverlay(final ModularGuiContext context, final WidgetThemeEntry<?> widgetTheme) {
        if (overlay != null) overlay.draw(context, 0, 0, area.width, area.height, widgetTheme);
    }

    /** Lays this widget out in its parent's box; the size first, so the position can be measured from the far side. */
    public void layout(final Area parentArea) {
        final int pw = parentArea.width, ph = parentArea.height;
        final Integer l = left == null ? null : left.getAsInt();
        final Integer r = right == null ? null : right.getAsInt();
        final Integer t = top == null ? null : top.getAsInt();
        final Integer b = bottom == null ? null : bottom.getAsInt();
        final int w = widthRelOffset != null ? (int) (widthRelOffset.getAsDouble() * pw)
            : width != null ? width.getAsInt()
                : widthRel >= 0 ? (int) (widthRel * pw) : l != null && r != null ? pw - l - r : defaultWidth();
        final int h = height != null ? height.getAsInt()
            : heightRel >= 0 ? (int) (heightRel * ph - marginTop - marginBottom)
                : t != null && b != null ? ph - t - b : defaultHeight() - marginBottom;
        final int x = l != null ? l : r != null ? pw - r - w : 0;
        final int y = t != null ? t : b != null ? ph - b - h : 0;
        place(parentArea, x, y, Math.max(0, w), Math.max(0, h));
    }

    protected int defaultWidth() {
        return 18;
    }

    protected int defaultHeight() {
        return 18;
    }

    protected boolean hasHorizontalPos() {
        return left != null || right != null;
    }

    protected boolean hasVerticalPos() {
        return top != null || bottom != null;
    }

    public void place(final Area parentArea, final int rx, final int ry, final int w, final int h) {
        area.rx = rx;
        area.ry = ry;
        area.set(parentArea.x + rx, parentArea.y + ry, w, h);
    }

    /** Lays out this widget's children in its box. */
    public void layoutChildren() {}

    public void scheduleResize() {}
}
