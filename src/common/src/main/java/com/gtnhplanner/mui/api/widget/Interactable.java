package com.gtnhplanner.mui.api.widget;

import com.gtnhplanner.compat.gl.Keyboard;
import com.gtnhplanner.compat.mc.GuiScreen;
import com.gtnhplanner.mui.api.UpOrDown;

/** A widget that takes mouse and key input. */
public interface Interactable {

    default Result onMousePressed(final int mouseButton) {
        return Result.ACCEPT;
    }

    default boolean onMouseRelease(final int mouseButton) {
        return false;
    }

    default Result onMouseTapped(final int mouseButton) {
        return Result.IGNORE;
    }

    default Result onKeyPressed(final char typedChar, final int keyCode) {
        return Result.IGNORE;
    }

    default boolean onKeyRelease(final char typedChar, final int keyCode) {
        return false;
    }

    default boolean onMouseScroll(final UpOrDown scrollDirection, final int amount) {
        return false;
    }

    default void onMouseDrag(final int mouseButton, final long timeSinceClick) {}

    static boolean hasControlDown() {
        return GuiScreen.isCtrlKeyDown();
    }

    static boolean hasShiftDown() {
        return GuiScreen.isShiftKeyDown();
    }

    static boolean hasAltDown() {
        return Keyboard.isKeyDown(Keyboard.KEY_LMENU) || Keyboard.isKeyDown(Keyboard.KEY_RMENU);
    }

    static boolean isKeyComboCtrlX(final int key) {
        return key == Keyboard.KEY_X && hasControlDown() && !hasShiftDown() && !hasAltDown();
    }

    static boolean isKeyComboCtrlV(final int key) {
        return key == Keyboard.KEY_V && hasControlDown() && !hasShiftDown() && !hasAltDown();
    }

    static boolean isKeyComboCtrlC(final int key) {
        return key == Keyboard.KEY_C && hasControlDown() && !hasShiftDown() && !hasAltDown();
    }

    static boolean isKeyComboCtrlA(final int key) {
        return key == Keyboard.KEY_A && hasControlDown() && !hasShiftDown() && !hasAltDown();
    }

    static boolean isKeyPressed(final int key) {
        return Keyboard.isKeyDown(key);
    }

    enum Result {

        IGNORE(false, false), ACCEPT(true, false), STOP(false, true), SUCCESS(true, true);

        public final boolean accepts;
        public final boolean stops;

        Result(final boolean accepts, final boolean stops) {
            this.accepts = accepts;
            this.stops = stops;
        }
    }
}
