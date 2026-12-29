package com.gtnhplanner.mui.screen;

import java.util.ArrayList;
import java.util.List;

import com.gtnhplanner.mui.api.layout.IViewport;
import com.gtnhplanner.mui.api.widget.IFocusedWidget;
import com.gtnhplanner.mui.api.widget.IWidget;
import com.gtnhplanner.mui.api.widget.Interactable;
import com.gtnhplanner.mui.screen.viewport.GuiContext;
import com.gtnhplanner.mui.screen.viewport.LocatedWidget;
import com.gtnhplanner.mui.screen.viewport.ModularGuiContext;
import com.gtnhplanner.mui.utils.HoveredWidgetList;
import com.gtnhplanner.mui.widget.ParentWidget;
import com.gtnhplanner.mui.widget.WidgetTree;
import com.gtnhplanner.mui.widget.sizer.Area;

/** A layer of a screen: the main one, or a box opened over it. Its input follows ModularUI's order. */
public class ModularPanel extends ParentWidget<ModularPanel> implements IViewport {

    private final String panelName;
    private ModularScreen screen;
    private boolean open, invisible;
    private List<LocatedWidget> hovering = new ArrayList<>();
    private LocatedWidget pressed = LocatedWidget.EMPTY;
    private int pressedButton = -1;
    private boolean held;

    public ModularPanel(final String name) {
        this.panelName = name;
        name(name);
    }

    public static ModularPanel defaultPanel(final String name) {
        return new ModularPanel(name).size(176, 166);
    }

    public static ModularPanel defaultPanel(final String name, final int width, final int height) {
        return new ModularPanel(name).size(width, height);
    }

    public String getPanelName() {
        return panelName;
    }

    public ModularPanel fullScreenInvisible() {
        invisible = true;
        return full();
    }

    public ModularScreen screen() {
        return screen;
    }

    @Override
    public ModularScreen getScreen() {
        return screen;
    }

    @Override
    public ModularPanel getPanel() {
        return this;
    }

    @Override
    public boolean isValid() {
        return open;
    }

    public boolean isOpen() {
        return open;
    }

    public boolean isMainPanel() {
        return screen != null && screen.getMainPanel() == this;
    }

    void onOpen(final ModularScreen screen) {
        this.screen = screen;
        open = true;
        for (final IWidget c : new ArrayList<>(getChildren())) ((com.gtnhplanner.mui.widget.Widget<?>) c).initialise(this);
        onInit();
        layoutRoot(screen.getScreenArea());
        WidgetTree.onUpdate(this);
    }

    void onClose() {
        open = false;
        if (closeAction != null) closeAction.run();
        hovering = new ArrayList<>();
        dispose();
    }

    public void closeIfOpen() {
        if (!open || screen == null) return;
        if (isMainPanel()) screen.close();
        else screen.closePanel(this);
    }

    /** Lays this panel out on the screen: centred unless a side is set. */
    public void layoutRoot(final Area screenArea) {
        layout(screenArea);
        final Area a = getArea();
        if (!hasHorizontalPos()) place(screenArea, (screenArea.width - a.width) / 2, a.ry, a.width, a.height);
        if (!hasVerticalPos()) place(screenArea, a.rx, (screenArea.height - a.height) / 2, a.width, a.height);
        layoutChildren();
    }

    @Override
    public boolean canHover() {
        return !invisible;
    }

    public boolean closeOnOutOfBoundsClick() {
        return false;
    }

    public boolean disablePanelsBelow() {
        return false;
    }

    public boolean isDraggable() {
        return true;
    }

    public boolean shouldAnimate() {
        return true;
    }

    /** The widgets under the mouse on this panel, the topmost first. */
    List<LocatedWidget> findHovered(final int mx, final int my) {
        final HoveredWidgetList list = new HoveredWidgetList();
        if (isEnabled()) {
            final GuiContext stack = new GuiContext();
            stack.translate((float) getArea().x, (float) getArea().y);
            if (isInside(stack, mx, my, true)) list.add(this, stack.transform());
            getWidgetsAt(stack, list, mx, my);
        }
        hovering = list.list();
        return hovering;
    }

    /** Runs {@code action} with the context's mouse in the widget's own coordinates. */
    private <T> T at(final LocatedWidget w, final java.util.function.Supplier<T> action) {
        final ModularGuiContext context = screen.getContext();
        final var back = context.transform();
        context.setTransform(w.transform());
        try {
            return action.get();
        } finally {
            context.setTransform(back);
        }
    }

    private LocatedWidget focusedHere() {
        final LocatedWidget f = screen.getContext().getFocusedWidget();
        return f.getElement() != null && f.getElement().getPanel() == this ? f : LocatedWidget.EMPTY;
    }

    boolean onMousePressed(final int button) {
        final ModularGuiContext context = screen.getContext();
        LocatedWidget hit = LocatedWidget.EMPTY;
        final LocatedWidget beforeFocus = context.getFocusedWidget();
        boolean result = false;
        if (hovering.isEmpty()) {
            if (closeOnOutOfBoundsClick()) {
                closeIfOpen();
                result = true;
            }
        } else {
            for (final LocatedWidget w : hovering) {
                if (w.getElement() == null || !w.getElement().isValid()) continue;
                if (w.getElement() instanceof final Interactable i) {
                    final Interactable.Result r = at(w, () -> i.onMousePressed(button));
                    if (r.accepts) hit = w;
                    else if (r.stops) hit = LocatedWidget.EMPTY;
                    if (r.stops) {
                        result = true;
                        break;
                    }
                }
                if (screen == null) return true;
                if (at(w, () -> context.onHoveredClick(button, w))) {
                    hit = LocatedWidget.EMPTY;
                    result = true;
                    break;
                }
                if (!w.getElement().canClickThrough()) {
                    result = true;
                    hit = w;
                    break;
                }
            }
        }
        if (screen == null) return true;
        if (result && hit.getElement() instanceof IFocusedWidget) context.focus(hit);
        else if (context.getFocusedWidget() == beforeFocus) context.removeFocus();
        pressed = hit;
        pressedButton = button;
        held = true;
        return result;
    }

    /** Whether a mouse button pressed on this panel is still down. */
    public boolean isHeld() {
        return held;
    }

    boolean onMouseRelease(final int button) {
        final boolean was = held;
        held = false;
        if (!was || !isEnabled()) return false;
        final LocatedWidget focused = focusedHere();
        if (focused.getElement() instanceof final Interactable i && at(focused, () -> i.onMouseRelease(button)))
            return true;
        boolean pressedStillHovered = false;
        for (final LocatedWidget w : new ArrayList<>(hovering)) {
            if (w.getElement() == null || !w.getElement().isValid()) continue;
            if (w.getElement() == pressed.getElement()) {
                if (w.getElement() instanceof final Interactable i && at(w, () -> i.onMouseRelease(button))) return true;
                pressedStillHovered = true;
                break;
            }
        }
        for (final LocatedWidget w : new ArrayList<>(hovering)) {
            if (w.getElement() == null || !w.getElement().isValid() || w.getElement() == pressed.getElement()) continue;
            if (w.getElement() instanceof final Interactable i && at(w, () -> i.onMouseRelease(button))) return true;
        }
        return pressedStillHovered;
    }

    boolean onMouseDrag(final int button, final long sinceClick) {
        final IWidget w = pressed.getElement();
        if (held && button == pressedButton && w instanceof final Interactable i && w.isValid()) {
            at(pressed, () -> {
                i.onMouseDrag(button, sinceClick);
                return true;
            });
            return true;
        }
        return false;
    }

    boolean onKeyPressed(final char typedChar, final int keyCode) {
        final LocatedWidget focused = focusedHere();
        if (focused.getElement() instanceof final Interactable i) {
            final Interactable.Result r = at(focused, () -> i.onKeyPressed(typedChar, keyCode));
            if (r.stops) return true;
        }
        for (final LocatedWidget w : new ArrayList<>(hovering)) {
            if (w.getElement() == null || !w.getElement().isValid()) continue;
            if (w.getElement() instanceof final Interactable i) {
                final Interactable.Result r = at(w, () -> i.onKeyPressed(typedChar, keyCode));
                if (r.stops) return true;
            }
            if (!w.getElement().canClickThrough()) break;
        }
        return false;
    }

    boolean onKeyRelease(final char typedChar, final int keyCode) {
        final LocatedWidget focused = focusedHere();
        if (focused.getElement() instanceof final Interactable i && at(focused, () -> i.onKeyRelease(typedChar, keyCode)))
            return true;
        for (final LocatedWidget w : new ArrayList<>(hovering)) {
            if (w.getElement() == null || !w.getElement().isValid()) continue;
            if (w.getElement() instanceof final Interactable i && at(w, () -> i.onKeyRelease(typedChar, keyCode)))
                return true;
        }
        return false;
    }

    boolean onMouseScroll(final com.gtnhplanner.mui.api.UpOrDown direction, final int amount) {
        final LocatedWidget focused = focusedHere();
        if (focused.getElement() instanceof final Interactable i && at(focused, () -> i.onMouseScroll(direction, amount)))
            return true;
        for (final LocatedWidget w : new ArrayList<>(hovering)) {
            if (w.getElement() instanceof final Interactable i && w.getElement().isValid()
                && at(w, () -> i.onMouseScroll(direction, amount))) return true;
        }
        return false;
    }

    private Runnable closeAction;

    /** Runs when the panel closes. */
    public ModularPanel onCloseAction(final Runnable action) {
        closeAction = action;
        return this;
    }
}
