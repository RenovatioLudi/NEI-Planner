package com.gtnhplanner.compat.mc;

import com.gtnhplanner.compat.gl.Gfx;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
//#if >=26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif
import com.mojang.blaze3d.platform.InputConstants;

/**
 * A planner screen drawn over another screen (the viewer's recipe page), which stays in view behind it and comes back
 * when the planner's one is done.
 */
public final class McOverlay extends Screen {

    /**
     * Optional hook that renders the screen behind an overlay (for example, NEI's item panel and recipe page) instead
     * of calling {@code behind.render(...)} directly. Returning {@code true} skips the fallback render call.
     */
    @FunctionalInterface
    public interface BehindRenderer {
        //#if >=26.1.2
        boolean render(Screen behind, GuiGraphicsExtractor g, float partialTicks);
        //#else
        boolean render(Screen behind, GuiGraphics g, float partialTicks);
        //#endif
    }

    private static BehindRenderer behindRenderer;

    public static void setBehindRenderer(final BehindRenderer renderer) {
        behindRenderer = renderer;
    }

    private final Screen behind;
    private final GuiScreen gui;

    private McOverlay(final Screen behind, final GuiScreen gui) {
        super(Component.empty());
        this.behind = behind;
        this.gui = gui;
    }

    public static int guiWidth() {
        return net.minecraft.client.Minecraft.getInstance()
            .getWindow()
            .getGuiScaledWidth();
    }

    public static int guiHeight() {
        return net.minecraft.client.Minecraft.getInstance()
            .getWindow()
            .getGuiScaledHeight();
    }

    /** The screen showing, or the one a menu of the planner's lies over. */
    public static Screen beneath() {
        final Screen screen = Minecraft.screen();
        return screen instanceof final McOverlay overlay ? overlay.behind : screen;
    }

    /** The planner showing, or under a menu or a recipe window; null for none. */
    public static GuiScreen planner() {
        Screen screen = Minecraft.screen();
        if (screen instanceof final McOverlay overlay) screen = overlay.behind;
        return screen instanceof final McScreen planner ? planner.gui() : null;
    }

    /** The mouse in the game's GUI pixels. */
    public static int mouseX() {
        final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        return (int) (Minecraft.getMinecraft().mouseX() * guiWidth() / Math.max(1, mc.getWindow()
            .getWidth()));
    }

    public static int mouseY() {
        final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        return (int) (Minecraft.getMinecraft().mouseY() * guiHeight() / Math.max(1, mc.getWindow()
            .getHeight()));
    }

    public static void open(final GuiScreen gui) {
        final Screen screen = Minecraft.screen();
        if (screen instanceof final McOverlay o && o.gui == gui) return;
        if (screen != null) Minecraft.setScreen(new McOverlay(screen instanceof final McOverlay o ? o.behind : screen, gui));
    }

    public static void close(final GuiScreen gui) {
        if (Minecraft.screen() instanceof final McOverlay o && o.gui == gui) Minecraft.setScreen(o.behind);
    }

    @Override
    protected void init() {
        gui.width = width;
        gui.height = height;
    }

    @Override
    public boolean isPauseScreen() {
        return behind.isPauseScreen();
    }

    @Override
    public void removed() {
        gui.onGuiClosed();
    }

    // ---- drawing: the screen behind, then ours ----

    //#if >=26.4
    @Override
    public void extractRenderState(final GuiGraphicsExtractor g) {
        if (behindRenderer == null || !behindRenderer.render(behind, g, 0)) behind.extractRenderState(g);
        final Minecraft mc = Minecraft.getMinecraft();
        final double scale = (double) width / Math.max(1, mc.displayWidth);
        draw(g, (int) (mc.mouseX() * scale), (int) (mc.mouseY() * scale), 0);
    }

    @Override
    public void extractBackground(final GuiGraphicsExtractor g) {
        behind.extractBackground(g);
    }
    //#elif >=26.1.2
    @Override
    public void extractRenderState(final GuiGraphicsExtractor g, final int mouseX, final int mouseY,
        final float partialTicks) {
        if (behindRenderer == null || !behindRenderer.render(behind, g, partialTicks))
            behind.extractRenderState(g, -1, -1, partialTicks);
        draw(g, mouseX, mouseY, partialTicks);
    }

    @Override
    public void extractBackground(final GuiGraphicsExtractor g, final int mouseX, final int mouseY,
        final float partialTicks) {
        behind.extractBackground(g, -1, -1, partialTicks);
    }
    //#else
    @Override
    public void render(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTicks) {
        if (behindRenderer == null || !behindRenderer.render(behind, g, partialTicks))
            behind.render(g, -1, -1, partialTicks);
        draw(g, mouseX, mouseY, partialTicks);
    }
    //#endif

    //#if >=26.1.2
    private void draw(final GuiGraphicsExtractor g, final int mouseX, final int mouseY, final float partialTicks) {
    //#else
    private void draw(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTicks) {
    //#endif
        Gfx.begin(g);
        try {
            // Above the items of the screen behind.
            Gfx.nextLayer();
            //#if <26.1.2
            // Their items wrote depth, which the menu's flat panels would otherwise go under.
            com.mojang.blaze3d.systems.RenderSystem.clear(256, net.minecraft.client.Minecraft.ON_OSX);
            //#endif
            gui.drawScreen(mouseX, mouseY, partialTicks);
        } finally {
            Gfx.end();
        }
    }

    // ---- input ----

    private boolean pressed(final double x, final double y, final int raw) {
        final int button = raw == InputConstants.MOUSE_BUTTON_LEFT ? 0 : raw == InputConstants.MOUSE_BUTTON_RIGHT ? 1 : 2;
        return gui.mousePressed((int) x, (int) y, button);
    }

    //#if >=26.1.2
    @Override
    public boolean mouseClicked(final MouseButtonEvent event, final boolean doubled) {
        return pressed(event.x(), event.y(), event.button());
    }

    @Override
    public boolean keyPressed(final KeyEvent event) {
        com.gtnhplanner.compat.gl.Keyboard.newEvent();
        return gui.keyTyped('\0', event.key());
    }
    //#else
    @Override
    public boolean mouseClicked(final double x, final double y, final int raw) {
        return pressed(x, y, raw);
    }

    @Override
    public boolean keyPressed(final int key, final int scanCode, final int modifiers) {
        com.gtnhplanner.compat.gl.Keyboard.newEvent();
        return gui.keyTyped('\0', key);
    }
    //#endif

    //#if 1.20.1
    @Override
    public boolean mouseScrolled(final double x, final double y, final double amount) {
        return true;
    }
    //#else
    @Override
    public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
        return true;
    }
    //#endif
}
