package com.gtnhplanner.compat.jei;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.McOverlay;
import com.gtnhplanner.nei.PlanButton;
import com.gtnhplanner.nei.PlanMenu;
import com.gtnhplanner.ui.sound.Sfx;

import codechicken.nei.api.API;
import codechicken.nei.api.RecipeButton;
import codechicken.nei.api.RecipeId;
import codechicken.nei.api.RecipeInfo;
import net.minecraft.network.chat.Component;

/**
 * The plan button on NEI Rewrite's recipe window, which draws no JEI recipe buttons. NEI's classes are touched only
 * here: load this class only when NEI Rewrite is in.
 */
public final class NeiPlanButton implements RecipeButton {

    //#if >=26.1.2
    private static final net.minecraft.resources.Identifier MARK =
    //#else
    private static final net.minecraft.resources.ResourceLocation MARK =
    //#endif
        new com.gtnhplanner.compat.mc.ResourceLocation(GtnhPlanner.MODID, "textures/gui/nei_plan_button.png").id();

    /** The planner's button for each recipe NEI has shown; empty when the viewer's recipe is not found. */
    private final Map<RecipeId, Optional<PlanButton>> buttons = new HashMap<>();
    /** The viewer they were read from: a new one (another world) starts over. */
    private mezz.jei.api.runtime.IJeiRuntime readFrom;

    public static void register() {
        API.addRecipeButton(new NeiPlanButton());
    }

    private Optional<PlanButton> button(final RecipeInfo recipe) {
        // Asked every frame, and a viewer that is not ready yet has no answer to keep.
        if (JeiAccess.runtime() == null) return Optional.empty();
        if (readFrom != JeiAccess.runtime()) {
            readFrom = JeiAccess.runtime();
            buttons.clear();
        }
        return buttons.computeIfAbsent(recipe.id(), id -> {
            try {
                return JeiRecipes.shown(recipe.type(), recipe.outputs(), recipe.inputs())
                    .map(ref -> {
                        final PlanButton button = new PlanButton(ref);
                        button.beforeAdd = API::closeRecipes;
                        return button;
                    });
            } catch (final RuntimeException e) {
                GtnhPlanner.LOG.warn("Could not read the recipe NEI shows as {}", id, e);
                return Optional.empty();
            }
        });
    }

    /** {@link JeiRecipes#shown} for a recipe on NEI's window. */
    private static List<ItemStack[]> shown(final RecipeInfo recipe) {
        final List<ItemStack[]> out = new ArrayList<>();
        try {
            final var picks = API.currentSelection(recipe);
            for (int i = 0; i < recipe.inputs()
                .size(); i++) {
                final var items = recipe.inputs()
                    .get(i);
                if (items.size() < 2) continue;
                final ItemStack first = ItemStack.of(items.get(0));
                final ItemStack on = ItemStack.of(items.get(Math.floorMod(picks.pick(i), items.size())));
                if (first != null && on != null) out.add(new ItemStack[] { first, on });
            }
        } catch (final LinkageError | RuntimeException e) {
            GtnhPlanner.LOG.warn("NEI did not say what it shows on {}", recipe.id(), e);
        }
        return out;
    }

    @Override
    public boolean shows(final RecipeInfo recipe) {
        return !recipe.outputs()
            .isEmpty()
            || !recipe.inputs()
                .isEmpty();
    }

    @Override
    public RecipeButton.Texture texture(final RecipeInfo recipe, final boolean hovered) {
        // Two 8-pixel pictures side by side, plain then hovered.
        return new RecipeButton.Texture(MARK, hovered ? 8 : 0, 0, 8, 8, 16, 8, 0xFFFFFFFF);
    }

    @Override
    public boolean enabled(final RecipeInfo recipe) {
        return button(recipe).isPresent();
    }

    @Override
    public List<Component> tooltip(final RecipeInfo recipe) {
        return button(recipe).map(
            b -> PlanMenu.INSTANCE.tooltip(b)
                .stream()
                .<Component>map(Component::literal)
                .toList())
            .orElse(List.of());
    }

    @Override
    public void onClick(final RecipeInfo recipe, final int mouseButton) {
        final Optional<PlanButton> found = button(recipe);
        if (found.isEmpty()) {
            Sfx.DENY.play();
            return;
        }
        // NEI does not say where its button is: the menu opens at the mouse, which is on it.
        final PlanButton button = found.get();
        button.place(McOverlay.mouseX() - 6, McOverlay.mouseY() - 6, 12);
        button.slots = () -> shown(recipe);
        PlanMenu.INSTANCE.click(button);
    }
}
