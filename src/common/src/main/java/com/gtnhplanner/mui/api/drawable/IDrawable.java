package com.gtnhplanner.mui.api.drawable;

import com.gtnhplanner.mui.screen.viewport.GuiContext;
import com.gtnhplanner.mui.theme.WidgetThemeEntry;

/** Something drawn into a rectangle. */
@FunctionalInterface
public interface IDrawable {

    IDrawable NONE = (ctx, x, y, w, h, theme) -> {};

    void draw(GuiContext context, int x, int y, int width, int height, WidgetThemeEntry<?> widgetTheme);
}
