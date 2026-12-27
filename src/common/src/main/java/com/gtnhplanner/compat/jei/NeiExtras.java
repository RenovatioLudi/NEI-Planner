package com.gtnhplanner.compat.jei;

import java.util.List;
import java.util.Optional;

import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.McScreen;
import com.gtnhplanner.compat.mc.Minecraft;
import com.gtnhplanner.ui.Planner;

import codechicken.nei.api.API;
import codechicken.nei.api.BarButton;
import codechicken.nei.api.Hovered;
import codechicken.nei.api.RecipeButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

/**
 * GTNH Planner's key on NEI Rewrite's button bar, its click on a listed item, and NEI's favorites, as GTNH Planner
 * adds them to NEI. These need NEI Rewrite 1.5.0: load this class only when NEI Rewrite is in, and expect a
 * LinkageError from an older one.
 */
public final class NeiExtras {

    private NeiExtras() {}

    public static void register() {
        API.addBarButton(new Key());
        // On the planner a click on the item list looks the item up, cheat mode or not: there is no inventory to give
        // into. Bookmarks, history and craftables keep NEI's own clicks.
        API.addItemClick((screen, item, button) -> {
            if (button > 1 || item.where() != Hovered.Where.ITEM_PANEL || !onPlanner(screen)) return false;
            // NEI's own lookup, which reads its fluid entries as fluids.
            if (button == 0) API.openRecipes(item.stack());
            else API.openUsages(item.stack());
            return true;
        });
        try {
            API.suppressItemZoom(screen -> screen instanceof McScreen);
        } catch (final LinkageError ignored) {}
        com.gtnhplanner.compat.mc.McOverlay.setBehindRenderer((behind, g, partialTicks) -> {
            try {
                return API.renderBehindOverlay(behind, g, partialTicks);
            } catch (final LinkageError e) {
                return false;
            }
        });
    }

    public static Optional<String> fluidId(final net.minecraft.world.item.ItemStack stack) {
        return API.fluidId(stack);
    }

    public static boolean favorite(final ItemStack stack) {
        return API.isFavorite(stack.vanilla());
    }

    private static boolean onPlanner(final Screen screen) {
        return screen instanceof McScreen && Planner.isPlanner(Minecraft.getMinecraft().currentScreen);
    }

    /** Opens the planner, or closes it back to the screen it was opened from. */
    private static final class Key implements BarButton {

        //#if >=26.1.2
        private static final net.minecraft.resources.Identifier LOGO =
        //#else
        private static final net.minecraft.resources.ResourceLocation LOGO =
        //#endif
            new com.gtnhplanner.compat.mc.ResourceLocation(GtnhPlanner.MODID, "textures/gui/logo.png").id();

        @Override
        public RecipeButton.Texture texture(final Screen screen, final boolean hovered) {
            return new RecipeButton.Texture(LOGO, 0, 0, 16, 16, 16, 16, 0xFFFFFFFF);
        }

        /**
         * The size of NEI's own wrench and bookmarks pictures; added buttons get 12 unless they ask. No
         * {@code @Override}, so this also compiles against an NEI Rewrite that predates the method.
         */
        public int iconSize() {
            return 16;
        }

        @Override
        public List<Component> tooltip(final Screen screen) {
            return List.of(Component.literal("NEI Planner"),
                Component.literal("\u00a77Click: open the planner, or close it"));
        }

        /**
         * GTNH goes back to the screen the planner was opened from. A chest or a machine was shut when the planner
         * opened over it, so here it closes to the inventory.
         */
        @Override
        public void onClick(final Screen screen, final int mouseButton) {
            if (mouseButton != 0) return;
            if (!(screen instanceof McScreen)) {
                GtnhPlanner.openWhenReady();
                return;
            }
            final var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player != null) Minecraft.setScreen(new InventoryScreen(mc.player));
        }
    }
}
