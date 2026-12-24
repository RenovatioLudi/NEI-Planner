package com.gtnhplanner.compat.forge;

import com.gtnhplanner.compat.mc.GuiScreen;

public final class GuiOpenEvent {

    public final GuiScreen gui;

    public GuiOpenEvent(final GuiScreen gui) {
        this.gui = gui;
    }
}
