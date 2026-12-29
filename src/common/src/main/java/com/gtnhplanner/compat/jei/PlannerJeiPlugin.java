package com.gtnhplanner.compat.jei;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.compat.Platform;
import com.gtnhplanner.compat.gl.Keyboard;
import com.gtnhplanner.compat.mc.GuiScreen;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.McScreen;
import com.gtnhplanner.mui.integration.recipeviewer.RecipeViewerIngredientProvider;
import com.gtnhplanner.compat.mc.ResourceLocation;
import com.gtnhplanner.ui.BoardScreen;
import com.gtnhplanner.ui.Planner;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
//#if >=26.1.2
import mezz.jei.api.recipe.types.IRecipeType;
//#else
import mezz.jei.api.recipe.RecipeType;
//#endif

/**
 * The planner's part in the recipe viewer (JEI, or NEI Rewrite through JEI's API): the plan button on every recipe,
 * + adding straight to an open board, and items dragged from the list onto it.
 */
@JeiPlugin
public final class PlannerJeiPlugin implements IModPlugin {

    @Override
    //#if >=26.1.2
    public net.minecraft.resources.Identifier getPluginUid() {
    //#else
    public net.minecraft.resources.ResourceLocation getPluginUid() {
    //#endif
        return new ResourceLocation(GtnhPlanner.MODID, "jei").id();
    }

    @Override
    public void onRuntimeAvailable(final IJeiRuntime runtime) {
        JeiAccess.set(runtime);
    }

    @Override
    public void onRuntimeUnavailable() {
        JeiAccess.set(null);
    }

    private static <I> IClickableIngredient<I> clickable(final ITypedIngredient<I> typed, final Rect2i area) {
        return new IClickableIngredient<I>() {

            @Override
            public ITypedIngredient<I> getTypedIngredient() {
                return typed;
            }

            @Override
            public Rect2i getArea() {
                return area;
            }
        };
    }

    @Override
    public void registerAdvanced(final IAdvancedRegistration registration) {
        final IDrawable mark = registration.getJeiHelpers()
            .getGuiHelper()
            .drawableBuilder(new ResourceLocation(GtnhPlanner.MODID, "textures/gui/nei_plan_button.png").id(), 0, 0, 8, 8)
            .setTextureSize(16, 8)
            .build();
        try {
            PlanButtons.register(registration, mark);
        } catch (final LinkageError e) {
            GtnhPlanner.LOG.warn("This JEI is too old for a plan button on its recipe pages: {}", e.toString());
        }
    }

    @Override
    public void registerRecipeTransferHandlers(final IRecipeTransferRegistration registration) {
        registration.getJeiHelpers()
            .getAllRecipeTypes()
            .forEach(type -> transfer(registration, type));
    }

    //#if >=26.1.2
    private static <R> void transfer(final IRecipeTransferRegistration registration, final IRecipeType<R> type) {
    //#else
    private static <R> void transfer(final IRecipeTransferRegistration registration, final RecipeType<R> type) {
    //#endif
        registration.addRecipeTransferHandler(new IRecipeTransferHandler<McScreen.Menu, R>() {

            @Override
            public Class<? extends McScreen.Menu> getContainerClass() {
                return McScreen.Menu.class;
            }

            @Override
            public java.util.Optional<MenuType<McScreen.Menu>> getMenuType() {
                return java.util.Optional.empty();
            }

            @Override
            //#if >=26.1.2
            public IRecipeType<R> getRecipeType() {
            //#else
            public RecipeType<R> getRecipeType() {
            //#endif
                return type;
            }

            @Override
            public IRecipeTransferError transferRecipe(final McScreen.Menu menu, final R recipe,
                final IRecipeSlotsView slots, final Player player, final boolean max, final boolean run) {
                if (run && JeiRecipes.parentScreen() != null
                    && Planner.screenOf(JeiRecipes.parentScreen()) instanceof final BoardScreen board) {
                    JeiRecipes.category(type.getUid()
                        .toString())
                        .ifPresent(category -> {
                            @SuppressWarnings("unchecked")
                            final var ref = JeiRecipes.ref((mezz.jei.api.recipe.category.IRecipeCategory<R>) category, recipe);
                            board.session()
                                .addRecipe(ref.handler, ref.recipeIndex, JeiRecipes.shown(slots));
                        });
                }
                return null;
            }
        }, type);
    }

    @Override
    public void registerGuiHandlers(final IGuiHandlerRegistration registration) {
        // The planner's own area: NEI hid its buttons and bookmarks there (FlowchartGuiHandler.modifyVisiblity), and
        // the viewer leaves them off what a screen says it covers. A recipe page over the planner has them as usual.
        registration.addGuiContainerHandler(McScreen.class, new IGuiContainerHandler<McScreen>() {

            @Override
            public List<Rect2i> getGuiExtraAreas(final McScreen screen) {
                return JeiRecipes.parentScreen() != null ? List.of()
                    : List.of(new Rect2i(0, 0, McScreen.plannerWidth(screen.width), screen.height));
            }

            // NEI Rewrite takes its R, U and bookmark keys over the board from here. With JEI the planner handles those
            // keys itself (GuiContainerWrapper), so JEI must not be answered.
            @Override
            public Optional<IClickableIngredient<?>> getClickableIngredientUnderMouse(final McScreen screen,
                final double mouseX, final double mouseY) {
                if (!Platform.isModLoaded("notenoughitems")) return Optional.empty();
                // Ctrl+A is the board's "select all". NEI matches its keys by name alone and would bookmark instead.
                if (GuiScreen.isCtrlKeyDown() && Keyboard.isKeyDown(Keyboard.KEY_A)) return Optional.empty();
                final var mui = Planner.screenOf(screen.gui());
                if (mui == null || mui.typing()) return Optional.empty();
                if (!(mui.getContext()
                    .getHovered() instanceof final RecipeViewerIngredientProvider provider)) return Optional.empty();
                return JeiRecipes.typed(provider.getStackForRecipeViewer())
                    .map(typed -> clickable(typed, new Rect2i((int) mouseX, (int) mouseY, 1, 1)));
            }
        });
        registration.addGhostIngredientHandler(McScreen.class, new IGhostIngredientHandler<McScreen>() {

            @Override
            public <I> List<Target<I>> getTargetsTyped(final McScreen screen, final ITypedIngredient<I> ingredient,
                final boolean start) {
                final List<Target<I>> out = new ArrayList<>();
                if (!(Planner.screenOf(screen.gui()) instanceof final BoardScreen board)) return out;
                // A fluid in the list is carried as NEI's fluid items were.
                final ItemStack fluid = JeiRecipes.display(ingredient);
                final ItemStack one = fluid != null ? fluid
                    : ingredient.getIngredient() instanceof final net.minecraft.world.item.ItemStack stack
                        ? ItemStack.of(stack, 1)
                        : null;
                if (one == null) return out;
                final int[] area = board.dropArea();
                out.add(new Target<I>() {

                    @Override
                    public Rect2i getArea() {
                        return new Rect2i(area[0], area[1], area[2], area[3]);
                    }

                    @Override
                    public void accept(final I value) {
                        board.dropFromViewer(one);
                    }
                });
                return out;
            }

            @Override
            public void onComplete() {}
        });
    }
}
