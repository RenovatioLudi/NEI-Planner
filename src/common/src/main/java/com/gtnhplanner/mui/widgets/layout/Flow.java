package com.gtnhplanner.mui.widgets.layout;

import com.gtnhplanner.mui.api.widget.IWidget;
import com.gtnhplanner.mui.widget.ParentWidget;
import com.gtnhplanner.mui.widget.Widget;
import com.gtnhplanner.mui.widget.sizer.Area;

/** A row or column that lays its children out one after another, an expanded child taking what is left. */
public class Flow extends ParentWidget<Flow> {

    private final boolean row;
    private boolean collapseDisabled;

    private Flow(final boolean row) {
        this.row = row;
    }

    public static Flow row() {
        return new Flow(true);
    }

    public static Flow column() {
        return new Flow(false);
    }

    public Flow collapseDisabledChild() {
        collapseDisabled = true;
        return this;
    }

    @Override
    public void layoutChildren() {
        final Area a = getArea();
        // Fixed children first, to know what an expanded one gets.
        int used = 0, expanding = 0;
        for (final IWidget c : getChildren()) {
            final Widget<?> w = (Widget<?>) c;
            if (collapseDisabled && !w.isEnabled()) continue;
            w.layout(a);
            if (isExpanded(w)) expanding++;
            else used += row ? w.getArea().width : w.getArea().height;
        }
        final int share = expanding == 0 ? 0 : Math.max(0, (row ? a.width : a.height) - used) / expanding;
        int at = 0;
        for (final IWidget c : getChildren()) {
            final Widget<?> w = (Widget<?>) c;
            if (collapseDisabled && !w.isEnabled()) continue;
            final Area ca = w.getArea();
            int cw = ca.width, ch = ca.height;
            if (isExpanded(w)) {
                if (row) cw = share;
                else ch = share;
            }
            w.place(a, row ? at : ca.rx, row ? ca.ry : at, cw, ch);
            w.layoutChildren();
            at += row ? cw : ch;
        }
    }

    private static boolean isExpanded(final Widget<?> w) {
        return w.isExpandedWidget();
    }
}
