package com.gtnhplanner.mui.api.widget;

import java.util.List;

import com.gtnhplanner.mui.api.layout.IViewportStack;
import com.gtnhplanner.mui.screen.ModularPanel;
import com.gtnhplanner.mui.screen.ModularScreen;
import com.gtnhplanner.mui.screen.viewport.ModularGuiContext;
import com.gtnhplanner.mui.widget.sizer.Area;

/** One element of a screen's widget tree. */
public interface IWidget {

    Area getArea();

    IWidget getParent();

    void scheduleResize();

    ModularPanel getPanel();

    ModularScreen getScreen();

    ModularGuiContext getContext();

    String getName();

    List<IWidget> getChildren();

    default boolean hasChildren() {
        return !getChildren().isEmpty();
    }

    boolean isEnabled();

    boolean isValid();

    boolean canHover();

    default boolean canClickThrough() {
        return true;
    }

    boolean isHovering();

    /** Whether the point, in screen coordinates, is on this widget as the stack places it. */
    boolean isInside(IViewportStack stack, int mx, int my, boolean transform);
}
