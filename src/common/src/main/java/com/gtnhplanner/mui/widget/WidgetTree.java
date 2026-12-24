package com.gtnhplanner.mui.widget;

import java.util.ArrayList;

import com.gtnhplanner.compat.gl.GL11;
import com.gtnhplanner.mui.api.layout.IViewport;
import com.gtnhplanner.mui.api.layout.IViewportStack;
import com.gtnhplanner.mui.api.widget.IWidget;
import com.gtnhplanner.mui.drawable.Stencil;
import com.gtnhplanner.mui.screen.viewport.GuiContext;
import com.gtnhplanner.mui.screen.viewport.ModularGuiContext;
import com.gtnhplanner.mui.theme.WidgetThemeEntry;
import com.gtnhplanner.mui.utils.HoveredWidgetList;

/** Drawing, ticking and finding widgets through a tree. */
public final class WidgetTree {

    private WidgetTree() {}

    public static void onUpdate(final IWidget widget) {
        ((Widget<?>) widget).onUpdate();
        for (final IWidget c : new ArrayList<>(widget.getChildren())) onUpdate(c);
    }

    /**
     * Set while a plan picture draws a screenful at a time: every widget draws, so one just off the screenful still
     * leaves its name and shadow on it, and names are placed the same on every screenful.
     */
    public static boolean drawAll;

    /**
     * Draws the widget and everything under it. The context's matrix is already where the parent's is; a widget moves it
     * to its own corner, a viewport then moves it again for its children.
     */
    public static void drawTree(final IWidget parent, final ModularGuiContext context) {
        if (!parent.isEnabled()) return;
        final Widget<?> widget = (Widget<?>) parent;
        context.pushMatrix();
        context.translate((float) parent.getArea().rx, (float) parent.getArea().ry);
        final boolean seen = drawAll || Stencil.isInsideScissorArea(parent.getArea(), context);
        if (seen) {
            GL11.glColor4f(1, 1, 1, 1);
            widget.drawBackground(context, WidgetThemeEntry.DEFAULT);
            widget.draw(context, WidgetThemeEntry.DEFAULT);
            widget.drawOverlay(context, WidgetThemeEntry.DEFAULT);
        }
        final IViewport viewport = parent instanceof final IViewport v ? v : null;
        if (viewport != null) {
            if (seen) viewport.preDraw(context, false);
            context.pushMatrix();
            viewport.transformChildren(context);
            if (seen) viewport.preDraw(context, true);
        }
        for (final IWidget c : new ArrayList<>(parent.getChildren())) drawTree(c, context);
        if (viewport != null) {
            if (seen) viewport.postDraw(context, true);
            context.popMatrix();
            if (seen) viewport.postDraw(context, false);
        }
        context.popMatrix();
    }

    /**
     * Gathers the widgets at the screen point under {@code parent}, the topmost ending up first: every one of them, as
     * ModularUI2 does, since a widget that cannot be hovered still takes clicks. {@code stack} sits at {@code parent}'s
     * children.
     */
    public static void childrenAt(final IWidget parent, final IViewportStack stack, final HoveredWidgetList widgets,
        final int x, final int y) {
        for (final IWidget child : parent.getChildren()) {
            if (!child.isEnabled()) continue;
            stack.pushMatrix();
            stack.translate((float) child.getArea().rx, (float) child.getArea().ry);
            if (child.isInside(stack, x, y, true))
                widgets.add(child, ((GuiContext) stack).transform());
            if (child instanceof final IViewport viewport) {
                stack.pushMatrix();
                viewport.transformChildren(stack);
                viewport.getWidgetsAt(stack, widgets, x, y);
                stack.popMatrix();
            } else if (child.hasChildren()) childrenAt(child, stack, widgets, x, y);
            stack.popMatrix();
        }
    }
}
