package com.gtnhplanner.api;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nonnull;

import com.gtnhplanner.compat.mc.Blocks;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.mc.FluidContainerRegistry;
import com.gtnhplanner.compat.mc.FluidRegistry;
import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.OreDictionary;

import com.google.common.collect.ArrayListMultimap;
import com.gtnhplanner.Compat;
import com.gtnhplanner.client.GuiHelper;
import com.gtnhplanner.client.IngredientColors;
import com.gtnhplanner.client.PlannerColors;
import com.gtnhplanner.data.properties.PropertyProvider;
import com.gtnhplanner.data.properties.RecipeProperty;
import com.gtnhplanner.data.properties.ResourceProperty;
import com.gtnhplanner.data.provider.DefaultProvider;
import com.gtnhplanner.power.Energy;

public final class RecipePropertyAPI {

    private static final ArrayListMultimap<Class<?>, PropertyProvider> extractors = ArrayListMultimap.create();

    public static final RecipeProperty<Integer> DURATION_TICKS = RecipeProperty.<Integer>builder("duration_ticks", 0)
        .build();

    public static final ResourceProperty<ItemStack> ITEM = ResourceProperty.builder("item", new ItemStack(Blocks.dirt))
        .displayFormatter(ItemStack::getDisplayName)
        .amountFormatter(GuiHelper::formatRate)
        .amountExtractor(stack -> stack.stackSize)
        .amountUpdater((stack, newAmount) -> stack.stackSize = newAmount)
        .connectionChecker(RecipePropertyAPI::itemsMatch)
        // The same item: its id, meta and NBT. Sharing an ore name (Lapis Lazuli and Lapis Dust do) lets two items
        // wire, never makes two outputs one.
        .sameChecker((a, b) -> a.getItem() != null && a.isItemEqual(b) && ItemStack.areItemStackTagsEqual(a, b))
        .hashCodeExtractor(
            s -> 31 * s.getItem()
                .hashCode() + s.getItemDamage())
        .keyExtractor(
            stack -> "item:" + com.gtnhplanner.compat.mc.Item.itemRegistry.getNameForObject(stack.getItem())
                + ":"
                + stack.meta())
        .copier(ItemStack::copy)
        .displayStackProvider(stack -> stack)
        .colorProvider(IngredientColors::itemColor)
        .pinInputColor(PlannerColors.PIN_INPUT.getColor())
        .pinOutputColor(PlannerColors.PIN_OUTPUT.getColor())
        .arrowColor(PlannerColors.ARROW_ITEM.getColor())
        .build();

    public static final ResourceProperty<FluidStack> FLUID = ResourceProperty
        .<FluidStack>builder("fluid", new FluidStack(FluidRegistry.WATER, 0, null))
        .displayFormatter(FluidStack::getLocalizedName)
        // Buckets past a thousand litres, litres below, and the same suffix table over whichever
        // unit is in play - so a big line reads 1.0kB rather than running out of digits at 1000.0B.
        .amountFormatter(amount -> {
            if (amount >= 1000f) return GuiHelper.trimTrailingZeros(GuiHelper.formatRate(amount / 1000f)) + "B";
            return GuiHelper.trimTrailingZeros(GuiHelper.formatRate(amount)) + "mB";
        })
        .amountExtractor(fs -> fs.amount)
        .amountUpdater((fs, newAmount) -> fs.amount = newAmount)
        .connectionChecker(FluidStack::isFluidEqual)
        .hashCodeExtractor(
            fs -> fs.getFluid()
                .hashCode())
        .keyExtractor(
            fs -> "fluid:" + fs.getFluid()
                .getName())
        .copier(FluidStack::copy)
        // A stack that stands for the fluid, as GregTech's display items did.
        .displayStackProvider(ItemStack::display)
        .colorProvider(IngredientColors::fluidColor)
        .pinInputColor(PlannerColors.PIN_FLUID_IN.getColor())
        .pinOutputColor(PlannerColors.PIN_FLUID_OUT.getColor())
        .arrowColor(PlannerColors.ARROW_FLUID.getColor())
        .build();

    /**
     * Energy as a resource ({@link Energy}): a generator's output port, or what a craft consumes (mana, source), per
     * craft. A port connects to every port of its unit.
     */
    public static final ResourceProperty<Energy> POWER = ResourceProperty.<Energy>builder("power", new Energy(0, Energy.Unit.EU))
        .displayFormatter(e -> e.unit.title())
        .amountFormatter(perSecond -> GuiHelper.formatRate(perSecond / 20f) + " EU/t")
        .amountExtractor(e -> (int) Math.min(Integer.MAX_VALUE, Math.round(e.perCraft)))
        .amountUpdater((e, amount) -> e.perCraft = amount)
        .connectionChecker((a, b) -> a.unit == b.unit)
        .hashCodeExtractor(e -> e.key().hashCode())
        .keyExtractor(Energy::key)
        .colorProvider(e -> Energy.AMBER)
        .pinInputColor(0xFF000000 | Energy.AMBER)
        .pinOutputColor(0xFF000000 | Energy.AMBER)
        .arrowColor(0xFF000000 | Energy.AMBER)
        .build();

    private static boolean itemsMatch(final ItemStack a, final ItemStack b) {
        if (a.getItem() == null || b.getItem() == null) return false;
        if (a.isItemEqual(b)) return true;
        final int[] idsA = OreDictionary.getOreIDs(a);
        final int[] idsB = OreDictionary.getOreIDs(b);
        if (idsA.length == 0 || idsB.length == 0) return false;
        for (final int idA : idsA) {
            for (final int idB : idsB) {
                if (idA == idB) return true;
            }
        }
        return false;
    }

    public static void registerExtractor(final Class<?> handlerClass, final PropertyProvider extractor) {
        extractors.put(handlerClass, extractor);
    }

    @Nonnull
    public static List<PropertyProvider> getExtractors(final Class<?> handlerClass) {
        final List<PropertyProvider> result = new ArrayList<>();
        Class<?> clazz = handlerClass;
        while (clazz != null) {
            result.addAll(extractors.get(clazz));
            clazz = clazz.getSuperclass();
        }
        return result;
    }

    @Nonnull
    public static PropertyProvider getExtractor(final Class<?> handlerClass) {
        final List<PropertyProvider> list = getExtractors(handlerClass);
        return list.isEmpty() ? DefaultProvider.INSTANCE : list.get(0);
    }

    public static void reset() {
        extractors.clear();
    }
}
