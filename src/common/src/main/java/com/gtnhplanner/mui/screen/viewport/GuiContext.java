package com.gtnhplanner.mui.screen.viewport;

import java.util.ArrayDeque;
import java.util.Deque;

import com.gtnhplanner.mui.api.layout.IViewport;
import com.gtnhplanner.mui.api.layout.IViewportStack;
import com.gtnhplanner.mui.api.widget.IWidget;

/** A stack of transforms with the mouse seen through it. */
public class GuiContext implements IViewportStack {

    protected Transform current = Transform.NONE;
    private final Deque<Transform> saved = new ArrayDeque<>();
    protected int absMouseX, absMouseY;
    protected float partialTicks;

    /** Where a widget's own coordinates sit on the screen, following every viewport above it. */
    public static Transform transformOf(final IWidget widget) {
        final Deque<IWidget> chain = new ArrayDeque<>();
        for (IWidget w = widget; w != null; w = w.getParent()) chain.addFirst(w);
        final GuiContext stack = new GuiContext();
        IWidget parent = null;
        for (final IWidget w : chain) {
            if (parent instanceof final IViewport viewport) viewport.transformChildren(stack);
            stack.translate((float) w.getArea().rx, (float) w.getArea().ry);
            parent = w;
        }
        return stack.current;
    }

    public void reset() {
        current = Transform.NONE;
        saved.clear();
    }

    public Transform transform() {
        return current;
    }

    public void setTransform(final Transform t) {
        current = t;
    }

    @Override
    public void pushMatrix() {
        saved.push(current);
    }

    @Override
    public void popMatrix() {
        current = saved.pop();
    }

    @Override
    public void translate(final float x, final float y) {
        current = current.translate(x, y);
    }

    @Override
    public void scale(final float x, final float y) {
        current = current.scale(x);
    }

    @Override
    public int transformX(final float x, final float y) {
        return Math.round(x * current.s() + current.x());
    }

    @Override
    public int transformY(final float x, final float y) {
        return Math.round(y * current.s() + current.y());
    }

    @Override
    public int unTransformX(final float x, final float y) {
        return (int) Math.floor(current.toLocalX(x));
    }

    @Override
    public int unTransformY(final float x, final float y) {
        return (int) Math.floor(current.toLocalY(y));
    }

    public void updateState(final int mouseX, final int mouseY, final float partialTicks) {
        this.absMouseX = mouseX;
        this.absMouseY = mouseY;
        this.partialTicks = partialTicks;
    }

    public int getAbsMouseX() {
        return absMouseX;
    }

    public int getAbsMouseY() {
        return absMouseY;
    }

    public int getMouseX() {
        return unTransformX(absMouseX, absMouseY);
    }

    public int getMouseY() {
        return unTransformY(absMouseX, absMouseY);
    }

    public float getPartialTicks() {
        return partialTicks;
    }
}
