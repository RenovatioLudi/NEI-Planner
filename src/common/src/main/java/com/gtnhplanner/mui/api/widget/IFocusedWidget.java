package com.gtnhplanner.mui.api.widget;

import com.gtnhplanner.mui.screen.viewport.ModularGuiContext;

/** A widget that keeps the keyboard after it is clicked. */
public interface IFocusedWidget {

    boolean isFocused();

    default void onFocus(final ModularGuiContext context) {}

    default void onRemoveFocus(final ModularGuiContext context) {}
}
