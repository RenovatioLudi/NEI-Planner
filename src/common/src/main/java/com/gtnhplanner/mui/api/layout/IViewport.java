package com.gtnhplanner.mui.api.layout;

import com.gtnhplanner.mui.api.widget.IWidget;
import com.gtnhplanner.mui.screen.viewport.ModularGuiContext;
import com.gtnhplanner.mui.utils.HoveredWidgetList;
import com.gtnhplanner.mui.widget.WidgetTree;

/** A widget that transforms (pans, zooms, clips) its children. */
public interface IViewport extends IWidget {

    default void transformChildren(final IViewportStack stack) {}

    default void getWidgetsAt(final IViewportStack stack, final HoveredWidgetList widgets, final int x, final int y) {
        WidgetTree.childrenAt(this, stack, widgets, x, y);
    }

    default void preDraw(final ModularGuiContext context, final boolean transformed) {}

    default void postDraw(final ModularGuiContext context, final boolean transformed) {}
}
