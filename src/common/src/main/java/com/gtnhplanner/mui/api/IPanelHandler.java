package com.gtnhplanner.mui.api;

import java.util.function.BiFunction;

import com.gtnhplanner.mui.screen.ModularPanel;

/** Opens a second panel over a screen. */
public interface IPanelHandler {

    static IPanelHandler simple(final ModularPanel parent, final BiFunction<ModularPanel, Object, ModularPanel> builder,
        final boolean subPanel) {
        return new IPanelHandler() {

            private ModularPanel opened;

            @Override
            public void openPanel() {
                if (parent.getScreen() == null) return;
                opened = builder.apply(parent, null);
                parent.getScreen().open(opened);
            }

            @Override
            public void closePanel() {
                if (opened != null) opened.closeIfOpen();
            }
        };
    }

    void openPanel();

    void closePanel();
}
