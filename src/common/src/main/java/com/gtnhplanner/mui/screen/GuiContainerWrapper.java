package com.gtnhplanner.mui.screen;

import com.gtnhplanner.compat.gl.Keyboard;
import com.gtnhplanner.compat.mc.GuiContainer;
import com.gtnhplanner.compat.mc.Minecraft;
import com.gtnhplanner.mui.api.UpOrDown;
import com.gtnhplanner.compat.jei.JeiRecipes;
import com.gtnhplanner.mui.integration.recipeviewer.RecipeViewerIngredientProvider;

/** The game screen a {@link ModularScreen} lives in: it hands on drawing, ticks and input. */
public final class GuiContainerWrapper extends GuiContainer {

    private final ModularScreen screen;

    public GuiContainerWrapper(final ModularContainer container, final ModularScreen screen) {
        this.screen = screen;
        screen.setCloser(() -> Minecraft.getMinecraft()
            .displayGuiScreen(null));
    }

    public ModularScreen getScreen() {
        return screen;
    }

    @Override
    public void initGui() {
        screen.show(width, height);
        // The area the planner covers, so the recipe viewer's list takes what is left.
        final var panel = screen.getMainPanel();
        final float k = width == 0 ? 1 : (float) width / Math.max(1, screen.getScreenArea().width);
        setCovered((int) Math.ceil(panel.getArea().width * k), (int) Math.ceil(panel.getArea().height * k));
    }

    @Override
    public void updateScreen() {
        screen.onUpdate();
    }

    @Override
    public void drawScreen(final int mouseX, final int mouseY, final float partialTicks) {
        screen.refresh(screen.toScreenX(mouseX), screen.toScreenY(mouseY), partialTicks);
        screen.drawScreen();
    }

    @Override
    public void drawForeground() {
        screen.drawForeground();
    }

    private void refresh(final int mouseX, final int mouseY) {
        screen.refresh(screen.toScreenX(mouseX), screen.toScreenY(mouseY), 0);
    }

    @Override
    public boolean mousePressed(final int mouseX, final int mouseY, final int button) {
        refresh(mouseX, mouseY);
        return screen.onMousePressed(button);
    }

    @Override
    public boolean mouseReleased(final int mouseX, final int mouseY, final int button) {
        refresh(mouseX, mouseY);
        return screen.onMouseRelease(button);
    }

    @Override
    public boolean mouseDragged(final int mouseX, final int mouseY, final int button, final long sinceClick) {
        refresh(mouseX, mouseY);
        return screen.onMouseDrag(button, sinceClick);
    }

    /** Parts of a notch not yet acted on. */
    private double scrolled;

    /**
     * A touchpad sends a notch in many small parts, where 1.7.10's wheel only ever gave whole ones: they add up here.
     * The game's scroll sensitivity is taken back out, so a wheel's notch is one step whatever it is set to.
     */
    @Override
    public boolean mouseScrolled(final int mouseX, final int mouseY, final double amount) {
        refresh(mouseX, mouseY);
        if (scrolled * amount < 0) scrolled = 0;
        scrolled += amount / net.minecraft.client.Minecraft.getInstance().options.mouseWheelSensitivity()
            .get();
        final int notches = (int) (Math.abs(scrolled) + 1e-6);
        if (notches == 0) return true;
        final UpOrDown way = scrolled > 0 ? UpOrDown.UP : UpOrDown.DOWN;
        scrolled -= Math.copySign(notches, scrolled);
        return screen.onMouseScroll(way, notches * 120);
    }

    /** ModularUI's order: the screen first, then Esc closes everything and the inventory key the top box. */
    @Override
    public boolean keyTyped(final char typedChar, final int keyCode) {
        if (screen.onKeyPressed(typedChar, keyCode)) return true;
        if (lookUp(keyCode)) return true;
        if (keyCode == Keyboard.KEY_ESCAPE) {
            screen.close();
            return true;
        }
        if (keyCode != 0 && Minecraft.getMinecraft().isInventoryKey(keyCode)) {
            screen.getPanelManager()
                .closeTop();
            return true;
        }
        return false;
    }

    /** The viewer's recipe, usage and bookmark keys over an item or fluid on the board, as NEI's R, U and A. */
    private boolean lookUp(final int keyCode) {
        final boolean uses = JeiRecipes.isLookupKey(keyCode, true);
        final boolean recipes = !uses && JeiRecipes.isLookupKey(keyCode, false);
        if (!uses && !recipes && !JeiRecipes.isBookmarkKey(keyCode)) return false;
        final var hovered = screen.getContext()
            .getHovered();
        if (!(hovered instanceof final RecipeViewerIngredientProvider provider)) return false;
        if (!uses && !recipes) return JeiRecipes.bookmark(provider.getStackToBookmark());
        final var stack = provider.getStackForRecipeViewer();
        return stack != null && JeiRecipes.show(stack, uses);
    }

    @Override
    public boolean keyReleased(final int keyCode) {
        return screen.onKeyRelease('\0', keyCode);
    }

    @Override
    public boolean typing() {
        return screen.typing();
    }

    @Override
    public void onGuiCovered() {
        screen.hide();
    }

    @Override
    public void onGuiClosed() {
        screen.dispose();
    }
}
