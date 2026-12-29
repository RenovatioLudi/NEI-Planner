package com.gtnhplanner.compat.mc;

import com.gtnhplanner.compat.Platform;
import com.gtnhplanner.compat.gl.Gfx;
import com.gtnhplanner.ui.canvas.PlanPicture;
import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
//#if >=26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif

/**
 * A modern screen around one of the planner's 1.7.10 screens. It is a container screen with an empty menu, so the recipe
 * viewer puts its lists beside it; nothing about the menu ever reaches the server.
 */
public class McScreen extends AbstractContainerScreen<McScreen.Menu> {

    private final GuiContainer gui;
    private long pressedAt;
    private EditBox typingBox;
    private boolean typing;
    private boolean jeiSearchFocused;
    /** Set while a resize swaps in a new screen for the same planner, which then is not closed. */
    private boolean replaced;
    /** A planner another screen has taken the place of, not yet closed: that screen may hand it back. */
    private static McScreen covered;
    /** Whether a recipe viewer's page has been over the covered planner. */
    private static boolean overPage;

    private McScreen(final GuiContainer gui) {
        //#if >=26.1.2
        super(new Menu(), player().getInventory(), Component.empty(), plannerWidth(guiWidth()), guiHeight() - MARGIN);
        //#else
        super(new Menu(), player().getInventory(), Component.empty());
        //#endif
        this.gui = gui;
    }

    /** GTNH's planner stops this far above the foot of the screen. */
    public static final int MARGIN = 22;

    /** The width the recipe viewer's list takes beside the planner, as NEI's panel did. */
    public static int viewerWidth(final int screenWidth) {
        if (!Platform.isModLoaded("jei") && !Platform.isModLoaded("notenoughitems")) return 0;
        // NEI's item panel for the planner: the Item Columns setting (nine by default) or as many as fit beside an
        // inventory, in whole slots, with the 6 pixels of padding the planner stopped short by (FlowchartLayoutStyle,
        // ItemPanel.calculateBounds).
        final int free = Math.min(com.gtnhplanner.ui.PlannerSettings.itemColumns() * 18 + 2, (screenWidth - 176) / 2 - 4);
        return Math.max(18, free / 18 * 18) + 6;
    }

    /** Lays the screen out again after the list's width changed, as a resized window would. */
    public static void relayout() {
        if (!(Minecraft.screen() instanceof final McScreen screen)) return;
        //#if >=26.1.2
        screen.resize(screen.width, screen.height);
        //#else
        screen.resize(net.minecraft.client.Minecraft.getInstance(), screen.width, screen.height);
        //#endif
    }

    public static int plannerWidth(final int screenWidth) {
        return screenWidth - viewerWidth(screenWidth);
    }

    private static int guiWidth() {
        return net.minecraft.client.Minecraft.getInstance()
            .getWindow()
            .getGuiScaledWidth();
    }

    private static int guiHeight() {
        return net.minecraft.client.Minecraft.getInstance()
            .getWindow()
            .getGuiScaledHeight();
    }

    private static Player player() {
        return net.minecraft.client.Minecraft.getInstance().player;
    }

    public static void open(final GuiContainer gui) {
        if (player() == null) return;
        final Screen now = Minecraft.screen();
        if (now instanceof final McScreen cur && cur.gui == gui) return;
        if (covered != null && covered.gui == gui) {
            final McScreen back = covered;
            covered = null;
            overPage = false;
            back.shownAgain();
            Minecraft.setScreen(back);
            return;
        }
        if (now instanceof final McScreen live && live.gui != gui) {
            live.replaced = true;
            live.gui.onGuiClosed();
        }
        closeCovered();
        // A chest or machine under the planner is shut first, or the server goes on holding it open.
        final var local = net.minecraft.client.Minecraft.getInstance().player;
        if (local.containerMenu != local.inventoryMenu) local.closeContainer();
        Minecraft.setScreen(new McScreen(gui));
    }

    /**
     * Once a tick. A covered planner is closed when the game goes back to play or leaves the world, and is the screen's
     * again when the screen over it (a recipe page, a menu) hands it back.
     */
    public static void checkCovered() {
        if (covered == null) return;
        final Screen now = Minecraft.screen();
        if (now == covered) {
            covered.shownAgain();
            covered = null;
            // Back from a recipe page: it turns like one, as it did going there.
            if (overPage) com.gtnhplanner.ui.sound.Sfx.PAGE.play();
            overPage = false;
        } else if (now == null || net.minecraft.client.Minecraft.getInstance().level == null) closeCovered();
        else if (!overPage && now.getClass()
            .getName()
            .contains("Recipe")) {
                // However it was opened (a port, R or U, the viewer's list), it turns like a page.
                overPage = true;
                com.gtnhplanner.ui.sound.Sfx.PAGE.play();
            }
    }

    /** From 26.1.2 a screen's size is fixed, so one handed back after the window changed takes a new screen. */
    private void shownAgain() {
        //#if >=26.1.2
        if (imageWidth != plannerWidth(width) || imageHeight != height - MARGIN) resize(width, height);
        //#endif
    }

    private static void closeCovered() {
        final McScreen gone = covered;
        covered = null;
        overPage = false;
        if (gone != null) gone.gui.onGuiClosed();
    }

    public GuiContainer gui() {
        return gui;
    }

    @Override
    protected void init() {
        //#if <26.1.2
        imageWidth = plannerWidth(width);
        imageHeight = height - MARGIN;
        //#endif
        super.init();
        leftPos = 0;
        topPos = 0;
        gui.setWorldAndResolution(Minecraft.getMinecraft(), width, height);
    }

    //#if >=26.1.2
    @Override
    public void resize(final int w, final int h) {
        // The planner's size is fixed per screen here, so a new size takes a new screen.
        replaced = true;
        Minecraft.setScreen(new McScreen(gui));
    }
    //#endif

    @Override
    protected void containerTick() {
        final boolean focused = com.gtnhplanner.compat.jei.JeiRecipes.searchFocused();
        if (focused && !jeiSearchFocused) {
            final var screen = com.gtnhplanner.ui.Planner.screenOf(gui);
            if (screen != null) screen.getContext().removeFocus();
        }
        jeiSearchFocused = focused;
        gui.updateScreen();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Minecraft.setScreen(null);
    }

    @Override
    public void removed() {
        textInput(false);
        if (!replaced) {
            PlanPicture.cancel("The planner closed");
            // Saved now, as 1.7.10's planner was: a game that is quitting never ticks again to close it.
            gui.onGuiCovered();
            covered = this;
        }
        super.removed();
    }

    // ---- drawing ----

    //#if >=26.4
    @Override
    public void extractRenderState(final GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        final Minecraft mc = Minecraft.getMinecraft();
        final double scale = (double) width / Math.max(1, mc.displayWidth);
        draw(g, (int) (mc.mouseX() * scale), (int) (mc.mouseY() * scale), 0);
    }

    @Override
    protected void extractLabels(final GuiGraphicsExtractor g) {}

    @Override
    public void extractBackground(final GuiGraphicsExtractor g) {
        g.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
    }
    //#elif >=26.1.2
    @Override
    public void extractRenderState(final GuiGraphicsExtractor g, final int mouseX, final int mouseY,
        final float partialTicks) {
        super.extractRenderState(g, mouseX, mouseY, partialTicks);
        draw(g, mouseX, mouseY, partialTicks);
    }

    @Override
    protected void extractLabels(final GuiGraphicsExtractor g, final int mouseX, final int mouseY) {}

    @Override
    public void extractBackground(final GuiGraphicsExtractor g, final int mouseX, final int mouseY,
        final float partialTicks) {
        g.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
    }
    //#elif >=1.21.1
    @Override
    public void render(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTicks) {
        super.render(g, mouseX, mouseY, partialTicks);
        draw(g, mouseX, mouseY, partialTicks);
    }

    @Override
    public void renderBackground(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTicks) {
        g.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
    }

    @Override
    protected void renderBg(final GuiGraphics g, final float partialTicks, final int mouseX, final int mouseY) {}

    @Override
    protected void renderLabels(final GuiGraphics g, final int mouseX, final int mouseY) {}
    //#else
    @Override
    public void render(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTicks) {
        g.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
        super.render(g, mouseX, mouseY, partialTicks);
        draw(g, mouseX, mouseY, partialTicks);
    }

    @Override
    protected void renderBg(final GuiGraphics g, final float partialTicks, final int mouseX, final int mouseY) {}

    @Override
    protected void renderLabels(final GuiGraphics g, final int mouseX, final int mouseY) {}
    //#endif

    /** FTB Library before it had an API to ask adds its buttons to every container screen: they go, dead here. */
    private void dropSidebar() {
        for (int i = children().size() - 1; i >= 0; i--) {
            final GuiEventListener child = children().get(i);
            if (child.getClass()
                .getName()
                .startsWith("dev.ftb.mods.ftblibrary.sidebar.")) removeWidget(child);
        }
    }

    //#if >=26.1.2
    private void draw(final GuiGraphicsExtractor g, final int mouseX, final int mouseY, final float partialTicks) {
    //#else
    private void draw(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTicks) {
    //#endif
        dropSidebar();
        //#if >=26.1.2
        // The window still holds the last frame.
        PlanPicture.capture();
        //#endif
        Gfx.begin(g);
        try {
            gui.drawScreen(mouseX, mouseY, partialTicks);
            gui.drawForeground();
        } finally {
            Gfx.end();
        }
        //#if <=1.21.1
        g.flush();
        PlanPicture.capture();
        //#endif
        textInput(gui.typing());
    }

    // ---- input ----

    /** 1.7.10's mouse buttons: 0 left, 1 right, 2 middle. SDL, from 26.3, numbers them 1, 3, 2. */
    private static int button(final int raw) {
        if (raw == InputConstants.MOUSE_BUTTON_LEFT) return 0;
        if (raw == InputConstants.MOUSE_BUTTON_RIGHT) return 1;
        if (raw == InputConstants.MOUSE_BUTTON_MIDDLE) return 2;
        return raw;
    }

    private boolean pressed(final double x, final double y, final int raw) {
        if (PlanPicture.busy()) return true;
        pressedAt = System.currentTimeMillis();
        gui.mousePressed((int) x, (int) y, button(raw));
        return true; // never on to the container's own clicks: there is no container
    }

    private boolean released(final double x, final double y, final int raw) {
        if (PlanPicture.busy()) return true;
        gui.mouseReleased((int) x, (int) y, button(raw));
        return true;
    }

    private boolean dragged(final double x, final double y, final int raw) {
        if (PlanPicture.busy()) return true;
        gui.mouseDragged((int) x, (int) y, button(raw), System.currentTimeMillis() - pressedAt);
        return true;
    }

    //#if >=26.1.2
    @Override
    public boolean mouseClicked(final MouseButtonEvent event, final boolean doubled) {
        return pressed(event.x(), event.y(), event.button());
    }

    @Override
    public boolean mouseReleased(final MouseButtonEvent event) {
        return released(event.x(), event.y(), event.button());
    }

    @Override
    public boolean mouseDragged(final MouseButtonEvent event, final double dx, final double dy) {
        return dragged(event.x(), event.y(), event.button());
    }

    @Override
    public boolean keyPressed(final KeyEvent event) {
        if (pictureKey(event.key())) return true;
        com.gtnhplanner.compat.gl.Keyboard.newEvent();
        return gui.keyTyped('\0', event.key()) || super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(final KeyEvent event) {
        return gui.keyReleased(event.key()) || super.keyReleased(event);
    }

    @Override
    public boolean charTyped(final CharacterEvent event) {
        com.gtnhplanner.compat.gl.Keyboard.newEvent();
        if (PlanPicture.busy()) return true;
        final int c = event.codepoint();
        return c <= Character.MAX_VALUE && gui.keyTyped((char) c, 0);
    }
    //#else
    @Override
    public boolean mouseClicked(final double x, final double y, final int raw) {
        return pressed(x, y, raw);
    }

    @Override
    public boolean mouseReleased(final double x, final double y, final int raw) {
        return released(x, y, raw);
    }

    @Override
    public boolean mouseDragged(final double x, final double y, final int raw, final double dx, final double dy) {
        return dragged(x, y, raw);
    }

    @Override
    public boolean keyPressed(final int key, final int scanCode, final int modifiers) {
        if (pictureKey(key)) return true;
        com.gtnhplanner.compat.gl.Keyboard.newEvent();
        return gui.keyTyped('\0', key) || super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(final int key, final int scanCode, final int modifiers) {
        return gui.keyReleased(key) || super.keyReleased(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(final char c, final int modifiers) {
        if (PlanPicture.busy()) return true;
        com.gtnhplanner.compat.gl.Keyboard.newEvent();
        return gui.keyTyped(c, 0);
    }
    //#endif

    //#if 1.20.1
    @Override
    public boolean mouseScrolled(final double x, final double y, final double amount) {
        if (PlanPicture.busy()) return true;
        gui.mouseScrolled((int) x, (int) y, amount);
        return true;
    }
    //#else
    @Override
    public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
        // A sideways scroll has no wheel step: 1.7.10 never saw one. With Shift held it is the wheel all the same,
        // which macOS turns sideways.
        if (PlanPicture.busy()) return true;
        final double wheel = scrollY != 0 || !com.gtnhplanner.mui.api.widget.Interactable.hasShiftDown() ? scrollY
            : scrollX;
        if (wheel != 0) gui.mouseScrolled((int) x, (int) y, wheel);
        return true;
    }
    //#endif

    /** While a picture of the plan is being taken, keys do nothing but Escape, which gives it up. */
    private static boolean pictureKey(final int key) {
        if (!PlanPicture.busy()) return false;
        if (key == InputConstants.KEY_ESCAPE) PlanPicture.cancel("Stopped");
        return true;
    }

    /**
     * NEI and other mods leave the keys alone while a screen's focused element is a text box. The planner draws its own
     * fields, so a box that is never shown stands in for the one with the cursor.
     */
    @Override
    public GuiEventListener getFocused() {
        if (!typing) return super.getFocused();
        if (typingBox == null) {
            typingBox = new EditBox(net.minecraft.client.Minecraft.getInstance().font, 0, 0, 0, 0, Component.empty());
        }
        typingBox.setFocused(true);
        return typingBox;
    }

    private void textInput(final boolean wanted) {
        if (typing == wanted) return;
        typing = wanted;
        // Off again with the cursor, or the game goes on taking text (an IME) for a box nobody types in.
        if (!wanted && typingBox != null && !com.gtnhplanner.compat.jei.JeiRecipes.searchFocused())
            typingBox.setFocused(false);
        // From 26.3 the keyboard only types while a screen asks for text.
        //#if >=26.3
        final var input = net.minecraft.client.Minecraft.getInstance()
            .textInputManager();
        if (wanted) input.startTextInput(this);
        else input.stopTextInput(this);
        //#endif
    }

    /** No slots, no items: the server never hears of it. */
    public static final class Menu extends AbstractContainerMenu {

        private Menu() {
            super(null, -1);
        }

        @Override
        public net.minecraft.world.item.ItemStack quickMoveStack(final Player player, final int slot) {
            return net.minecraft.world.item.ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(final Player player) {
            return true;
        }
    }
}
