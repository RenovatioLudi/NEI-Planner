package com.gtnhplanner.mui.widgets;

import java.util.function.IntPredicate;

import com.gtnhplanner.mui.api.widget.Interactable;
import com.gtnhplanner.mui.widget.Widget;

/** A clickable widget. */
public class ButtonWidget<W extends ButtonWidget<W>> extends Widget<W> implements Interactable {

    /** A button's theme gives it a face, so nothing under it is clicked through it. */
    @Override
    public boolean canClickThrough() {
        return false;
    }


    private IntPredicate pressed;
    private Runnable sound;

    public W onMousePressed(final IntPredicate action) {
        pressed = action;
        return self();
    }

    public W clickSound(final Runnable click) {
        sound = click;
        return self();
    }

    @Override
    public Result onMousePressed(final int mouseButton) {
        if (pressed == null || !pressed.test(mouseButton)) return Result.ACCEPT;
        if (sound != null) sound.run();
        return Result.SUCCESS;
    }
}
