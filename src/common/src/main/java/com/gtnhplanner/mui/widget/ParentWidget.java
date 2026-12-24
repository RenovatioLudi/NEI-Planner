package com.gtnhplanner.mui.widget;

import java.util.ArrayList;
import java.util.List;

import com.gtnhplanner.mui.api.widget.IWidget;

/** A widget with children. */
public class ParentWidget<W extends ParentWidget<W>> extends Widget<W> {

    private final List<IWidget> children = new ArrayList<>();

    public W child(final IWidget child) {
        children.add(child);
        if (isValid()) ((Widget<?>) child).initialise(this);
        return self();
    }

    public W childIf(final boolean condition, final java.util.function.Supplier<IWidget> child) {
        return condition ? child(child.get()) : self();
    }

    public boolean remove(final IWidget child) {
        if (!children.remove(child)) return false;
        ((Widget<?>) child).dispose();
        return true;
    }

    public void removeAll() {
        for (final IWidget c : new ArrayList<>(children)) remove(c);
    }

    /** As ModularUI2: a parent with nothing of its own to see is not hovered, and lets clicks through. */
    @Override
    public boolean canHover() {
        return hasLook();
    }

    @Override
    public boolean canClickThrough() {
        return !canHover();
    }

    @Override
    public List<IWidget> getChildren() {
        return children;
    }

    @Override
    public void initialise(final IWidget parent) {
        super.initialise(parent);
        for (final IWidget c : new ArrayList<>(children)) ((Widget<?>) c).initialise(this);
    }

    @Override
    public void dispose() {
        for (final IWidget c : new ArrayList<>(getChildren())) ((Widget<?>) c).dispose();
        super.dispose();
    }

    @Override
    public void layoutChildren() {
        for (final IWidget c : getChildren()) {
            final Widget<?> w = (Widget<?>) c;
            w.layout(getArea());
            w.layoutChildren();
        }
    }
}
