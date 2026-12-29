package com.gtnhplanner.nei;

import java.util.List;
import java.util.function.Supplier;

import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.nei.RecipeHandlerRef;
import com.gtnhplanner.ui.card.MachineChoices;

/**
 * The plan button on a recipe's layout in the viewer: puts the recipe in a plan, with the planner open or not, and
 * shows it there. Click: asks which plan and which machine (when the recipe's category has several). Shift-click: the
 * open plan, on the machine picked last time. {@link PlanMenu} does the work.
 */
public final class PlanButton {

    final RecipeHandlerRef handlerRef;
    /** Where it was last drawn, in screen pixels: its menus open beside it. */
    int screenX, screenY, width = 13;
    private List<MachineChoices.Choice> choices;
    /** What the recipe window it sits on has to do before the board shows, or null. */
    public Runnable beforeAdd;
    /** What the page is held on in the slots that take several items ({@code Node#pickShown}). */
    public Supplier<List<ItemStack[]>> slots = List::of;
    /** That, as of the last click: the page keeps cycling under the menus. */
    List<ItemStack[]> shown = List.of();

    public PlanButton(final RecipeHandlerRef ref) {
        this.handlerRef = ref;
    }

    public void place(final int x, final int y, final int size) {
        screenX = x;
        screenY = y;
        width = size;
    }

    /**
     * What the recipe can run on; worked out once, as reading a recipe is not free and the tooltip asks every frame.
     */
    List<MachineChoices.Choice> choices() {
        if (choices == null) choices = MachineChoices.of(handlerRef.handler, handlerRef.recipeIndex);
        return choices;
    }
}
