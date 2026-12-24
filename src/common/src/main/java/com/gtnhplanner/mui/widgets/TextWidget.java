package com.gtnhplanner.mui.widgets;

import com.gtnhplanner.compat.mc.Minecraft;
import com.gtnhplanner.mui.api.drawable.IKey;
import com.gtnhplanner.mui.screen.viewport.ModularGuiContext;
import com.gtnhplanner.mui.theme.WidgetThemeEntry;
import com.gtnhplanner.mui.widget.Widget;

/** A line of text, vertically centred. */
public class TextWidget<W extends TextWidget<W>> extends Widget<W> {

    private final IKey key;
    private int color = 0x404040;
    private boolean shadow;

    public TextWidget(final IKey key) {
        this.key = key;
    }

    public W color(final int color) {
        this.color = color;
        return self();
    }

    public W shadow(final boolean value) {
        this.shadow = value;
        return self();
    }

    @Override
    public void draw(final ModularGuiContext context, final WidgetThemeEntry<?> widgetTheme) {
        Minecraft.getMinecraft().fontRenderer.drawString(key.get(), 0, (getArea().height - 8) / 2, color, shadow);
    }
}
