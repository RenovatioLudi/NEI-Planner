package com.gtnhplanner.compat.jei;

import com.gtnhplanner.compat.nei.RecipeHandlerRef;
import com.gtnhplanner.nei.PlanButton;
import com.gtnhplanner.nei.PlanMenu;

import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.buttons.IButtonState;
import mezz.jei.api.gui.buttons.IIconButtonController;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
//#if >=26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif

/** The viewer's side of the plan button: its mark, its tooltip, its click. */
final class PlanButtonController implements IIconButtonController {

    private final PlanButton button;
    private final IDrawable mark;
    private final boolean plannable;

    <R> PlanButtonController(final IRecipeLayoutDrawable<R> layout, final IDrawable mark) {
        final RecipeHandlerRef ref = JeiRecipes.ref(layout.getRecipeCategory(), layout.getRecipe());
        this.button = new PlanButton(ref);
        this.button.slots = () -> JeiRecipes.shown(layout.getRecipeSlotsView());
        this.mark = mark;
        this.plannable = !ref.handler.getIngredientStacks(ref.recipeIndex)
            .isEmpty() || ref.handler.getResultStack(ref.recipeIndex) != null;
    }

    @Override
    public void initState(final IButtonState state) {
        state.setIcon(mark);
        state.setVisible(plannable);
        state.setActive(plannable);
    }

    @Override
    public boolean onPress(final IJeiUserInput input) {
        if (!input.isSimulate()) PlanMenu.INSTANCE.click(button);
        return true;
    }

    @Override
    public void getTooltips(final ITooltipBuilder tooltip) {
        for (final String line : PlanMenu.INSTANCE.tooltip(button)) tooltip.add(Component.literal(line));
    }

    //#if >=26.1.2
    @Override
    public void drawExtras(final GuiGraphicsExtractor g, final Rect2i area, final int mouseX, final int mouseY,
        final float partialTicks) {
    //#else
    @Override
    public void drawExtras(final GuiGraphics g, final Rect2i area, final int mouseX, final int mouseY,
        final float partialTicks) {
    //#endif
        button.place(area.getX(), area.getY(), area.getWidth());
    }
}
