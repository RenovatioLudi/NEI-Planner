package com.gtnhplanner.mui.screen.viewport;

import java.util.List;

import com.gtnhplanner.compat.gl.GL11;
import com.gtnhplanner.mui.api.widget.IDraggable;
import com.gtnhplanner.mui.api.widget.IFocusedWidget;
import com.gtnhplanner.mui.api.widget.IWidget;
import com.gtnhplanner.mui.screen.ModularScreen;
import com.gtnhplanner.mui.screen.UISettings;

/** A screen's context: the mouse, the focus and the widget being carried. While drawing, the GL matrix follows it. */
public class ModularGuiContext extends GuiContext {

    private final ModularScreen screen;
    private boolean drawing;
    private LocatedWidget focused = LocatedWidget.EMPTY;
    private List<LocatedWidget> hovered = List.of();
    private IDraggable draggable;
    private LocatedWidget draggableAt = LocatedWidget.EMPTY;
    private int dragButton = -1, dragStartX, dragStartY, lastDragX, lastDragY;
    private long dragStarted;
    private UISettings settings = new UISettings();

    public ModularGuiContext(final ModularScreen screen) {
        this.screen = screen;
    }

    public ModularScreen getScreen() {
        return screen;
    }

    public UISettings getUISettings() {
        return settings;
    }

    public void setSettings(final UISettings settings) {
        this.settings = settings;
    }

    public void setDrawing(final boolean drawing) {
        this.drawing = drawing;
    }

    @Override
    public void pushMatrix() {
        super.pushMatrix();
        if (drawing) GL11.glPushMatrix();
    }

    @Override
    public void popMatrix() {
        super.popMatrix();
        if (drawing) GL11.glPopMatrix();
    }

    @Override
    public void translate(final float x, final float y) {
        super.translate(x, y);
        if (drawing) GL11.glTranslatef(x, y, 0);
    }

    @Override
    public void scale(final float x, final float y) {
        super.scale(x, y);
        if (drawing) GL11.glScalef(x, y, 1);
    }

    public int getCurrentDrawingZ() {
        return 0;
    }

    public void setHovered(final List<LocatedWidget> hovered) {
        this.hovered = hovered;
    }

    /** The topmost widget under the mouse, or null. */
    public IWidget getHovered() {
        for (final LocatedWidget w : hovered) if (w.getElement().canHover()) return w.getElement();
        return null;
    }

    public boolean isHovered(final IWidget widget) {
        return getHovered() == widget;
    }

    public boolean isBelowMouse(final IWidget widget) {
        for (final LocatedWidget w : hovered) if (w.getElement() == widget) return true;
        return false;
    }

    public LocatedWidget getFocusedWidget() {
        if (focused.getElement() != null && !focused.getElement().isValid()) focused = LocatedWidget.EMPTY;
        return focused;
    }

    public boolean isFocused(final Object widget) {
        return getFocusedWidget().getElement() == widget;
    }

    public void focus(final IFocusedWidget widget) {
        focus(LocatedWidget.of((IWidget) widget));
    }

    public void focus(final LocatedWidget widget) {
        final IWidget next = widget.getElement();
        if (focused.getElement() == next) {
            focused = widget;
            return;
        }
        if (focused.getElement() instanceof final IFocusedWidget old) old.onRemoveFocus(this);
        focused = widget;
        if (next instanceof final IFocusedWidget now) now.onFocus(this);
    }

    public void removeFocus() {
        focus(LocatedWidget.EMPTY);
    }

    public boolean hasDraggable() {
        return draggable != null;
    }

    /** A press while something is carried puts it down, and does nothing else. */
    public boolean onMousePressed(final int button) {
        if ((button == 0 || button == 1) && draggable != null) {
            dropDraggable(true);
            return true;
        }
        return false;
    }

    public boolean onMouseReleased(final int button) {
        if (button == dragButton && draggable != null) {
            final long time = System.currentTimeMillis();
            dropDraggable(dragStartX == absMouseX && dragStartY == absMouseY || time - dragStarted < 100);
            return true;
        }
        return false;
    }

    private void dropDraggable(final boolean cancel) {
        final IDraggable held = draggable;
        draggable = null;
        final Transform back = current;
        current = draggableAt.transform();
        held.onDragEnd(!cancel);
        held.setMoving(false);
        current = back;
        dragButton = -1;
    }

    /** Picks up the widget under a press, when it allows it. */
    public boolean onHoveredClick(final int button, final LocatedWidget hit) {
        if (button != 0 && button != 1 || draggable != null) return false;
        if (!(hit.getElement() instanceof final IDraggable d)) return false;
        if (!d.onDragStart(button)) return false;
        d.setMoving(true);
        draggable = d;
        draggableAt = hit;
        dragStartX = lastDragX = absMouseX;
        dragStartY = lastDragY = absMouseY;
        dragButton = button;
        dragStarted = System.currentTimeMillis();
        return true;
    }

    /** Each frame: a moved mouse moves what is carried. */
    public void onFrameUpdate() {
        if (draggable == null || lastDragX == absMouseX && lastDragY == absMouseY) return;
        lastDragX = absMouseX;
        lastDragY = absMouseY;
        final Transform back = current;
        current = draggableAt.transform();
        draggable.onDrag(dragButton, dragStarted);
        current = back;
    }

    public void drawDraggable() {
        if (draggable == null) return;
        final Transform back = current;
        current = draggableAt.transform();
        GL11.glPushMatrix();
        GL11.glTranslatef(current.x(), current.y(), 0);
        GL11.glScalef(current.s(), current.s(), 1);
        draggable.drawMovingState(this, partialTicks);
        GL11.glPopMatrix();
        current = back;
    }
}
