package com.gtnhplanner.mui.api.widget;

import com.gtnhplanner.mui.screen.viewport.ModularGuiContext;
import com.gtnhplanner.mui.widget.sizer.Area;

/** A widget that can be picked up and carried. */
public interface IDraggable {

    boolean onDragStart(int button);

    void onDrag(int mouseButton, long timeSinceLastClick);

    void onDragEnd(boolean successful);

    void drawMovingState(ModularGuiContext context, float partialTicks);

    Area getMovingArea();

    boolean isMoving();

    void setMoving(boolean moving);

    default boolean canDropHere(final int x, final int y, final IWidget widget) {
        return true;
    }
}
