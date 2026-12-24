package com.gtnhplanner.mui.screen.viewport;

import com.gtnhplanner.mui.api.widget.IWidget;

/** A widget together with where it was found, so input reaches it in its own coordinates. */
public record LocatedWidget(IWidget element, Transform transform) {

    public static final LocatedWidget EMPTY = new LocatedWidget(null, Transform.NONE);

    public static LocatedWidget of(final IWidget widget) {
        return widget == null ? EMPTY : new LocatedWidget(widget, GuiContext.transformOf(widget));
    }

    public IWidget getElement() {
        return element;
    }
}
