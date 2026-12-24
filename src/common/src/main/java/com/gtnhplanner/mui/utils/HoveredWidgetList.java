package com.gtnhplanner.mui.utils;

import java.util.LinkedList;
import java.util.List;

import com.gtnhplanner.mui.api.widget.IWidget;
import com.gtnhplanner.mui.screen.viewport.LocatedWidget;
import com.gtnhplanner.mui.screen.viewport.Transform;

/** The widgets under the mouse, the topmost first. */
public final class HoveredWidgetList {

    private final List<LocatedWidget> list = new LinkedList<>();

    public void add(final IWidget widget, final Transform transform) {
        list.add(0, new LocatedWidget(widget, transform));
    }

    public List<LocatedWidget> list() {
        return list;
    }
}
