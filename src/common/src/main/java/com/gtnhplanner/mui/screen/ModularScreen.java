package com.gtnhplanner.mui.screen;

import java.util.ArrayList;
import java.util.List;

import com.gtnhplanner.compat.gl.GL11;
import com.gtnhplanner.compat.gl.Gfx;
import com.gtnhplanner.mui.api.UpOrDown;
import com.gtnhplanner.mui.screen.viewport.LocatedWidget;
import com.gtnhplanner.mui.screen.viewport.ModularGuiContext;
import com.gtnhplanner.mui.widget.WidgetTree;
import com.gtnhplanner.mui.widget.sizer.Area;

/** A screen of panels, the main one first and the boxes opened over it after. */
public class ModularScreen {

    private static ModularScreen current;

    private final String owner;
    private final ModularPanel main;
    private final List<ModularPanel> panels = new ArrayList<>();
    private final ModularGuiContext context = new ModularGuiContext(this);
    private final Area screenArea = new Area();
    private final PanelManager manager = new PanelManager();
    private Runnable closer = () -> {};
    private boolean opened;
    /** Another screen has its place for now: it has had its onClose, and keeps its panels. */
    private boolean hidden;

    public ModularScreen(final String owner, final ModularPanel main) {
        this.owner = owner;
        this.main = main;
    }

    public static ModularScreen getCurrent() {
        return current;
    }

    public String getOwner() {
        return owner;
    }

    public ModularPanel getMainPanel() {
        return main;
    }

    public ModularGuiContext getContext() {
        return context;
    }

    public PanelManager getPanelManager() {
        return manager;
    }

    public Area getScreenArea() {
        return screenArea;
    }

    public boolean isPanelOpen(final String name) {
        for (final ModularPanel p : panels) if (p.getPanelName().equals(name)) return true;
        return false;
    }

    /** What closing the screen does: the wrapper's to say. */
    void setCloser(final Runnable closer) {
        this.closer = closer;
    }

    public void close() {
        closer.run();
    }

    public void open(final ModularPanel panel) {
        if (panels.contains(panel)) return;
        panels.add(panel);
        panel.onOpen(this);
    }

    public void closePanel(final ModularPanel panel) {
        if (!panels.remove(panel)) return;
        context.removeFocus();
        panel.onClose();
    }

    /** The screen is shown, or shown again after another (the recipe viewer's page) covered it. */
    void show(final int width, final int height) {
        current = this;
        if (!opened) {
            opened = true;
            onResize(width, height);
            open(main);
            onOpen();
        } else {
            onResize(width, height);
            if (hidden) {
                hidden = false;
                onOpen();
            }
        }
    }

    /** Another screen took this one's place, as ModularUI told a covered screen: closed until it is shown again. */
    void hide() {
        if (!opened || hidden) return;
        hidden = true;
        onClose();
    }

    void dispose() {
        if (!opened) return;
        if (!hidden) onClose();
        hidden = false;
        for (int i = panels.size() - 1; i >= 0; i--) {
            final ModularPanel p = panels.remove(i);
            p.onClose();
        }
        opened = false;
        if (current == this) current = null;
    }

    public void onOpen() {}

    public void onClose() {}

    public void onResize(final int width, final int height) {
        screenArea.set(0, 0, width, height);
    }

    public void onUpdate() {
        for (final ModularPanel p : new ArrayList<>(panels)) if (p.isOpen()) WidgetTree.onUpdate(p);
    }

    /** The mouse from the game's GUI pixels to this screen's. */
    public int toScreenX(final int gameX) {
        return gameX;
    }

    public int toScreenY(final int gameY) {
        return gameY;
    }

    /** Lays the panels out and finds what is under the mouse; before input and before drawing. */
    public void refresh(final int mouseX, final int mouseY, final float partialTicks) {
        context.updateState(mouseX, mouseY, partialTicks);
        for (final ModularPanel p : panels) p.layoutRoot(screenArea);
        final List<LocatedWidget> hovered = new ArrayList<>();
        for (int i = panels.size() - 1; i >= 0; i--) {
            final ModularPanel p = panels.get(i);
            final List<LocatedWidget> here = p.findHovered(mouseX, mouseY);
            hovered.addAll(here);
            if (!here.isEmpty() && p != main) {
                // A box on top covers what is under it from hovering.
                for (int j = i - 1; j >= 0; j--) panels.get(j).findHovered(mouseX, mouseY);
                break;
            }
        }
        context.setHovered(hovered);
        context.onFrameUpdate();
    }

    /** Whether a widget is being typed into: one that has the focus may be taking no keys, as the board after a click. */
    public boolean typing() {
        return context.getFocusedWidget()
            .getElement() instanceof final com.gtnhplanner.mui.api.widget.IFocusedWidget field && field.isFocused();
    }

    public void drawScreen() {
        context.reset();
        context.setDrawing(true);
        for (final ModularPanel p : new ArrayList<>(panels)) {
            GL11.glColor4f(1, 1, 1, 1);
            WidgetTree.drawTree(p, context);
            Gfx.nextLayer();
        }
        context.setDrawing(false);
    }

    public void drawForeground() {
        context.reset();
        context.drawDraggable();
    }

    public boolean onMousePressed(final int mouseButton) {
        if (context.onMousePressed(mouseButton)) return true;
        for (int i = panels.size() - 1; i >= 0; i--) {
            if (i >= panels.size()) continue;
            final ModularPanel p = panels.get(i);
            if (p.onMousePressed(mouseButton)) return true;
            if (p.disablePanelsBelow()) break;
        }
        return false;
    }

    public boolean onMouseRelease(final int mouseButton) {
        if (context.onMouseReleased(mouseButton)) return true;
        for (int i = panels.size() - 1; i >= 0; i--) {
            if (i >= panels.size()) continue;
            final ModularPanel p = panels.get(i);
            if (p.onMouseRelease(mouseButton)) return true;
            if (p.disablePanelsBelow()) break;
        }
        return false;
    }

    public boolean onKeyPressed(final char typedChar, final int keyCode) {
        for (int i = panels.size() - 1; i >= 0; i--) {
            if (i >= panels.size()) continue;
            final ModularPanel p = panels.get(i);
            if (p.onKeyPressed(typedChar, keyCode)) return true;
            if (p.disablePanelsBelow()) break;
        }
        return false;
    }

    public boolean onKeyRelease(final char typedChar, final int keyCode) {
        for (int i = panels.size() - 1; i >= 0; i--) {
            if (i >= panels.size()) continue;
            if (panels.get(i).onKeyRelease(typedChar, keyCode)) return true;
        }
        return false;
    }

    public boolean onMouseScroll(final UpOrDown direction, final int amount) {
        for (int i = panels.size() - 1; i >= 0; i--) {
            if (i >= panels.size()) continue;
            final ModularPanel p = panels.get(i);
            if (p.onMouseScroll(direction, amount)) return true;
            if (p.disablePanelsBelow()) break;
        }
        return false;
    }

    public boolean onMouseDrag(final int mouseButton, final long sinceClick) {
        for (int i = panels.size() - 1; i >= 0; i--) {
            if (i >= panels.size()) continue;
            if (panels.get(i).onMouseDrag(mouseButton, sinceClick)) return true;
        }
        return false;
    }

    /** ModularUI's view of the open panels, the topmost first. */
    public final class PanelManager {

        public ModularPanel getTopMostPanel() {
            return panels.isEmpty() ? main : panels.get(panels.size() - 1);
        }

        public List<ModularPanel> getOpenPanels() {
            final List<ModularPanel> out = new ArrayList<>(panels);
            java.util.Collections.reverse(out);
            return out;
        }

        /** Closes the top box, or the screen. */
        public void closeTop() {
            getTopMostPanel().closeIfOpen();
        }
    }
}
