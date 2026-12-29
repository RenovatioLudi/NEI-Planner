package com.gtnhplanner.compat.jei;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.compat.mc.Fluid;
import com.gtnhplanner.compat.mc.FluidStack;
import com.gtnhplanner.compat.mc.Item;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.compat.nei.IRecipeHandler;
import com.gtnhplanner.compat.nei.PositionedStack;
import com.gtnhplanner.compat.nei.Recipe.RecipeId;
import com.gtnhplanner.compat.nei.RecipeHandlerRef;
import com.mojang.blaze3d.platform.InputConstants;

import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.ingredients.IIngredientTypeWithSubtypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiKeyMapping;
import mezz.jei.api.runtime.IJeiRuntime;

/** Reads recipes out of the viewer through JEI's API and opens its pages. */
public final class JeiRecipes {

    private static final Map<Object, JeiHandler<?>> HANDLERS = new HashMap<>();
    private static final Map<RecipeId, RecipeHandlerRef> FOUND = new HashMap<>();
    /** Ids no recipe answers to, so a card whose recipe is gone is searched for once, not at every rebuild. */
    private static final Set<RecipeId> MISSING = new HashSet<>();

    record Slots(List<PositionedStack> inputs, List<PositionedStack> outputs) {}

    private JeiRecipes() {}

    static void clear() {
        HANDLERS.clear();
        FOUND.clear();
        MISSING.clear();
        JeiIngredients.clear();
    }

    @SuppressWarnings("unchecked")
    public static <R> JeiHandler<R> handler(final IRecipeCategory<R> category) {
        return (JeiHandler<R>) HANDLERS.computeIfAbsent(uid(category), id -> {
            final String uid = (String) id;
            final boolean cooking = uid.equals(RecipeTypes.SMELTING.getUid()
                .toString())
                || uid.equals(RecipeTypes.BLASTING.getUid()
                    .toString())
                || uid.equals(RecipeTypes.SMOKING.getUid()
                    .toString())
                || uid.equals(RecipeTypes.CAMPFIRE_COOKING.getUid()
                    .toString());
            if (cooking) return new FurnaceRecipeHandler<>(category, 200);
            if (com.gtnhplanner.compat.gtceu.GtceuGame.isRecipe(
                category.getRecipeType()
                    .getRecipeClass()))
                return new GtRecipeHandler<>(category);
            if (uid.startsWith("hbm:")) return new NtmRecipeHandler<>(category);
            if (com.gtnhplanner.data.provider.mods.ModReaders.of(uid) != null) return new ModRecipeHandler<>(category);
            // Vanilla's brewing stand takes 400 ticks whatever it brews.
            return uid.equals(RecipeTypes.BREWING.getUid()
                .toString()) ? new FurnaceRecipeHandler<>(category, 400) : new JeiHandler<>(category);
        });
    }

    /** A recipe of a category as the planner holds one. */
    public static <R> RecipeHandlerRef ref(final IRecipeCategory<R> category, final R recipe) {
        final JeiHandler<R> handler = handler(category);
        return new RecipeHandlerRef(handler, handler.number(recipe));
    }

    private static String uid(final IRecipeCategory<?> category) {
        return category.getRecipeType()
            .getUid()
            .toString();
    }

    static Optional<IRecipeCategory<?>> category(final String uid) {
        final IJeiRuntime jei = JeiAccess.runtime();
        if (jei == null) return Optional.empty();
        return jei.getRecipeManager()
            .createRecipeCategoryLookup()
            .includeHidden()
            .get()
            .filter(c -> uid(c).equals(uid))
            .findFirst();
    }

    static <R> Slots read(final IRecipeCategory<R> category, final R recipe) {
        final List<PositionedStack> inputs = new ArrayList<>(), outputs = new ArrayList<>();
        final IJeiRuntime jei = JeiAccess.runtime();
        if (jei == null) return new Slots(inputs, outputs);
        jei.getRecipeManager()
            .createRecipeLayoutDrawable(
                category,
                recipe,
                jei.getJeiHelpers()
                    .getFocusFactory()
                    .getEmptyFocusGroup())
            .ifPresent(layout -> {
                for (final IRecipeSlotView slot : layout.getRecipeSlotsView()
                    .getSlotViews()) {
                    final boolean input = slot.getRole() == RecipeIngredientRole.INPUT;
                    if (!input && slot.getRole() != RecipeIngredientRole.OUTPUT) continue;
                    final PositionedStack read = stack(slot);
                    if (read != null) (input ? inputs : outputs).add(read);
                }
            });
        // JEI draws the brewing stand's three bottles; NEI's page, which the planner read, had one in and one out.
        if (category.getRecipeType()
            .getUid()
            .toString()
            .equals(
                RecipeTypes.BREWING.getUid()
                    .toString()))
            oneOfEach(inputs);
        return new Slots(inputs, outputs);
    }

    /**
     * For each input slot of a page that a lookup holds on one of its several items: its first item and that one. A
     * slot the page cycles through is left out, and so is a slot sharing an item with a single-item slot, unless it is
     * held on that very item, as the two may share a port. None with NEI Rewrite, which keeps cycling after a lookup.
     */
    static List<ItemStack[]> shown(final mezz.jei.api.gui.ingredient.IRecipeSlotsView slots) {
        final List<ItemStack[]> out = new ArrayList<>();
        if (com.gtnhplanner.compat.Platform.isModLoaded("notenoughitems")) return out;
        final Set<String> fixed = new HashSet<>();
        for (final IRecipeSlotView slot : slots.getSlotViews()) {
            if (slot.getRole() != RecipeIngredientRole.INPUT) continue;
            final PositionedStack read = stack(slot);
            if (read != null && read.item != null && read.items.length < 2)
                fixed.add(com.gtnhplanner.ui.card.CardDefaults.itemKey(read.item));
        }
        for (final IRecipeSlotView slot : slots.getSlotViews()) {
            if (slot.getRole() != RecipeIngredientRole.INPUT) continue;
            final PositionedStack read = stack(slot);
            if (read == null || read.item == null || read.items.length < 2 || !held(slot)) continue;
            if (!(slot.getDisplayedIngredient()
                .map(ITypedIngredient::getIngredient)
                .orElse(null) instanceof final net.minecraft.world.item.ItemStack on)) continue;
            final ItemStack made = ItemStack.of(on);
            if (made == null) continue;
            final String picked = com.gtnhplanner.ui.card.CardDefaults.itemKey(made);
            boolean shared = false;
            for (final ItemStack item : read.items) {
                final String key = com.gtnhplanner.ui.card.CardDefaults.itemKey(item);
                shared |= fixed.contains(key) && !key.equals(picked);
            }
            if (!shared) out.add(new ItemStack[] { read.item, made });
        }
        return out;
    }

    /**
     * Whether a slot of several items cycles through one alone, as a looked-up one does. JEI's API does not say what a
     * page is held on, so the slot's own list is read; false in a JEI that keeps it elsewhere.
     */
    private static boolean held(final IRecipeSlotView slot) {
        try {
            Object list;
            try {
                final Object ingredients = own(slot, "ingredients");
                final java.lang.reflect.Method shownOnes = ingredients.getClass()
                    .getDeclaredMethod("getDisplayIngredients");
                shownOnes.setAccessible(true);
                list = shownOnes.invoke(ingredients);
            } catch (final NoSuchFieldException e) {
                list = own(slot, "displayIngredients"); // JEI 15.20
            }
            return list instanceof final List<?> ones && ones.size() == 1;
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static Object own(final Object owner, final String name) throws ReflectiveOperationException {
        final java.lang.reflect.Field field = owner.getClass()
            .getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    /** Drops every slot that lists the same items as one before it. */
    private static void oneOfEach(final List<PositionedStack> slots) {
        final List<String> seen = new ArrayList<>();
        slots.removeIf(slot -> {
            final StringBuilder items = new StringBuilder();
            for (final ItemStack item : slot.items) items.append(com.gtnhplanner.ui.card.CardDefaults.itemKey(item))
                .append(' ');
            if (seen.contains(items.toString())) return true;
            seen.add(items.toString());
            return false;
        });
    }

    private static PositionedStack stack(final IRecipeSlotView slot) {
        final List<ItemStack> items = new ArrayList<>();
        FluidStack fluid = null;
        for (final ITypedIngredient<?> typed : slot.getAllIngredients()
            .toList()) {
            if (typed.getIngredient() instanceof final net.minecraft.world.item.ItemStack stack) {
                final FluidStack icon = NtmFluidIcons.read(stack);
                if (icon != null) {
                    if (fluid == null) fluid = icon;
                    continue;
                }
                final ItemStack made = ItemStack.of(stack);
                if (made != null) items.add(made);
            } else if (fluid == null) fluid = fluidOrOther(typed);
        }
        if (!items.isEmpty()) return new PositionedStack(items.toArray(new ItemStack[0]));
        return fluid == null ? null : new PositionedStack(fluid);
    }

    /** A listed fluid or other mod's ingredient as a stack the board takes; null for an item. */
    static ItemStack display(final ITypedIngredient<?> typed) {
        if (typed.getIngredient() instanceof final net.minecraft.world.item.ItemStack stack) {
            final FluidStack icon = NtmFluidIcons.read(stack);
            return icon == null ? null : ItemStack.display(icon);
        }
        final FluidStack fluid = fluidOrOther(typed);
        return fluid == null ? null : ItemStack.display(fluid);
    }

    /** What is not an item: a fluid, or else another mod's own ingredient. */
    private static FluidStack fluidOrOther(final ITypedIngredient<?> typed) {
        final FluidStack fluid = fluid(
            JeiAccess.runtime()
                .getJeiHelpers()
                .getPlatformFluidHelper(),
            typed);
        return fluid != null ? fluid : JeiIngredients.read(typed);
    }

    private static <T> FluidStack fluid(final IPlatformFluidHelper<T> helper, final ITypedIngredient<?> typed) {
        final IIngredientTypeWithSubtypes<net.minecraft.world.level.material.Fluid, T> type = helper
            .getFluidIngredientType();
        return typed.getIngredient(type)
            .map(value -> {
                final net.minecraft.world.level.material.Fluid base = type.getBase(value);
                final long amount = amount(type, value, helper.bucketVolume());
                if (base == net.minecraft.world.level.material.Fluids.EMPTY || amount <= 0) return null;
                final double exactMb = (double) amount * FluidStack.BUCKET / helper.bucketVolume();
                final int mb = Math.max(1, (int) Math.round(exactMb));
                if (varies(type, value)) {
                    final FluidStack own = JeiIngredients.read(typed);
                    if (own != null) {
                        own.amount = mb;
                        if (exactMb != mb) own.exactAmount = exactMb;
                        return own;
                    }
                }
                final FluidStack made = new FluidStack(Fluid.of(base), mb);
                if (exactMb != mb) made.exactAmount = exactMb;
                return made;
            })
            .orElse(null);
    }

    /**
     * Whether the fluid's data makes it another resource than the plain fluid, as with potions. Such a fluid is named
     * like another mod's ingredient, so each one is wired and counted on its own.
     */
    private static <T> boolean varies(
        final IIngredientTypeWithSubtypes<net.minecraft.world.level.material.Fluid, T> type, final T value) {
        try {
            final var helper = JeiAccess.runtime()
                .getIngredientManager()
                .getIngredientHelper(type);
            return !JeiIngredients.name(helper, type, value)
                .equals(JeiIngredients.name(helper, type, type.getDefaultIngredient(type.getBase(value))));
        } catch (final RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** A viewer fluid's amount, in the loader's units. The viewer's helper only tells it since JEI 15.7. */
    private static <T> long amount(final IIngredientTypeWithSubtypes<net.minecraft.world.level.material.Fluid, T> type,
        final T value, final long bucket) {
        try {
            return JeiAccess.runtime()
                .getIngredientManager()
                .getIngredientHelper(type)
                .getAmount(value);
        } catch (final NoSuchMethodError e) {
            try {
                // The loaders' fluid stacks say it themselves.
                final java.lang.reflect.Method own = value.getClass()
                    .getMethod("getAmount");
                own.setAccessible(true);
                return ((Number) own.invoke(value)).longValue();
            } catch (final ReflectiveOperationException | RuntimeException none) {
                return bucket;
            }
        }
    }

    /** What the recipe takes and makes, for a saved id to find it again without a registry name. */
    private static List<String> parts(final Slots slots) {
        final List<String> out = new ArrayList<>();
        for (final PositionedStack s : slots.outputs()) out.add("out " + part(s));
        for (final PositionedStack s : slots.inputs()) out.add("in " + part(s));
        return out;
    }

    private static String part(final PositionedStack s) {
        if (s.fluid != null) return "fluid:" + s.fluid.getFluid()
            .getName() + " " + s.fluid.amount;
        return "item:" + Item.itemRegistry.getNameForObject(s.item.getItem()) + ":" + s.item.meta() + " "
            + s.item.stackSize;
    }

    private static <R> String registryName(final IRecipeCategory<R> category, final R recipe) {
        return Objects.toString(category.getRegistryName(recipe), null);
    }

    public static RecipeId id(final IRecipeHandler handler, final int number) {
        if (!(handler instanceof final JeiHandler<?> jei)) throw new IllegalArgumentException("not a viewer recipe");
        return idOf(jei, number);
    }

    private static <R> RecipeId idOf(final JeiHandler<R> handler, final int number) {
        return new RecipeId(
            uid(handler.category()),
            registryName(handler.category(), handler.recipe(number)),
            parts(read(handler.category(), handler.recipe(number))));
    }

    /** The recipe a saved id names, by its registry name or else by what it takes and makes. */
    public static RecipeHandlerRef find(final RecipeId id) {
        if (id == null || JeiAccess.runtime() == null) return null;
        final RecipeHandlerRef known = FOUND.get(id);
        if (known != null) return known;
        if (MISSING.contains(id)) return null;
        final RecipeHandlerRef found = category(id.category).map(c -> findIn(c, id))
            .orElse(null);
        if (found != null) FOUND.put(id, found);
        else MISSING.add(id);
        return found;
    }

    private static <R> RecipeHandlerRef findIn(final IRecipeCategory<R> category, final RecipeId id) {
        try {
            final List<R> recipes = JeiAccess.runtime()
                .getRecipeManager()
                .createRecipeLookup(category.getRecipeType())
                .includeHidden()
                .get()
                .toList();
            // A category may give several recipes one name: the one that also takes and makes the same is it.
            R named = null;
            if (id.name != null) for (final R recipe : recipes) if (id.name.equals(registryName(category, recipe))) {
                if (parts(read(category, recipe)).equals(id.parts)) return ref(category, recipe);
                if (named == null) named = recipe;
            }
            if (named != null) return ref(category, named);
            for (final R recipe : recipes) if (parts(read(category, recipe)).equals(id.parts))
                return ref(category, recipe);
        } catch (final RuntimeException e) {
            GtnhPlanner.LOG.warn("Could not look up a recipe of {}", id.category, e);
        }
        return null;
    }

    public static List<PositionedStack> catalysts(final IRecipeHandler handler) {
        final IJeiRuntime jei = JeiAccess.runtime();
        if (jei == null || !(handler instanceof final JeiHandler<?> h)) return List.of();
        final List<PositionedStack> out = new ArrayList<>();
        final var reader = h instanceof final ModRecipeHandler<?> page
            ? com.gtnhplanner.data.provider.mods.ModReaders.of(page.uid())
            : null;
        jei.getRecipeManager()
            .createRecipeCatalystLookup(
                h.category()
                    .getRecipeType())
            .get()
            .forEach(typed -> {
                if (typed.getIngredient() instanceof final net.minecraft.world.item.ItemStack stack) {
                    final ItemStack made = ItemStack.of(stack);
                    if (made != null && (reader == null || reader.runs(uid(h.category()), made)))
                        out.add(new PositionedStack(new ItemStack[] { made }));
                }
            });
        if (reader != null) out.sort(Comparator.comparingInt(s -> reader.rank(uid(h.category()), s.item)));
        return out;
    }

    // ---- recipes another viewer shows ----

    /**
     * The recipe NEI Rewrite shows on its tab {@code title} with these stacks. NEI's ids are not JEI's, so the recipe
     * is found by what its slots hold.
     */
    static Optional<RecipeHandlerRef> shown(final String title, final List<net.minecraft.world.item.ItemStack> outputs,
        final List<List<net.minecraft.world.item.ItemStack>> inputs) {
        final IJeiRuntime jei = JeiAccess.runtime();
        final List<net.minecraft.world.item.ItemStack> used = inputs.stream()
            .filter(list -> !list.isEmpty())
            .findFirst()
            .orElse(List.of());
        if (jei == null || outputs.isEmpty() && used.isEmpty()) return Optional.empty();
        final boolean byOutput = !outputs.isEmpty();
        final net.minecraft.world.item.ItemStack keyStack = byOutput ? outputs.get(0) : used.get(0);
        final RecipeIngredientRole role = byOutput ? RecipeIngredientRole.OUTPUT : RecipeIngredientRole.INPUT;
        final Fluid neiFluid = neiFluid(keyStack);
        final IFocus<?> focus;
        if (neiFluid != null) {
            focus = fluidFocus(
                jei.getJeiHelpers()
                    .getPlatformFluidHelper(),
                role,
                new FluidStack(neiFluid, 1)).orElse(null);
        } else {
            focus = jei.getJeiHelpers()
                .getFocusFactory()
                .createFocus(role, VanillaTypes.ITEM_STACK, keyStack);
        }
        if (focus == null) return Optional.empty();
        final var mappedType = switch (title) {
            case "Shaped Crafting", "Shapeless Crafting" -> RecipeTypes.CRAFTING;
            case "Blast Furnace" -> RecipeTypes.BLASTING;
            case "Smoker" -> RecipeTypes.SMOKING;
            case "Campfire" -> RecipeTypes.CAMPFIRE_COOKING;
            case "Smithing" -> RecipeTypes.SMITHING;
            default -> null;
        };
        final List<? extends IRecipeCategory<?>> categories = jei.getRecipeManager()
            .createRecipeCategoryLookup()
            .limitFocus(List.of(focus))
            .get()
            .toList();
        final Optional<RecipeHandlerRef> exact = categories.stream()
            .filter(c -> mappedType != null ? c.getRecipeType()
                .equals(mappedType)
                : c.getTitle()
                    .getString()
                    .equals(title))
            .map(c -> shownIn(c, focus, outputs, inputs))
            .flatMap(Optional::stream)
            .findFirst();
        if (exact.isPresent()) return exact;
        return categories.stream()
            .filter(c -> !(mappedType != null ? c.getRecipeType()
                .equals(mappedType)
                : c.getTitle()
                    .getString()
                    .equals(title)))
            .map(c -> shownIn(c, focus, outputs, inputs))
            .flatMap(Optional::stream)
            .findFirst();
    }

    /** Decodes an NEI FluidDisplay / IngredientCarrier stack via NEI's optional API. */
    private static Fluid neiFluid(final net.minecraft.world.item.ItemStack stack) {
        if (!com.gtnhplanner.compat.Platform.isModLoaded("notenoughitems") || stack.isEmpty()) return null;
        try {
            return NeiExtras.fluidId(stack)
                .map(com.gtnhplanner.compat.mc.FluidRegistry::getFluid)
                .orElse(null);
        } catch (final LinkageError | RuntimeException e) {
            return null;
        }
    }

    private static <R> Optional<RecipeHandlerRef> shownIn(final IRecipeCategory<R> category, final IFocus<?> focus,
        final List<net.minecraft.world.item.ItemStack> outputs,
        final List<List<net.minecraft.world.item.ItemStack>> inputs) {
        return JeiAccess.runtime()
            .getRecipeManager()
            .createRecipeLookup(category.getRecipeType())
            .limitFocus(List.of(focus))
            .get()
            .filter(recipe -> {
                final Slots slots = read(category, recipe);
                return holds(
                    slots.outputs(),
                    outputs.stream()
                        .map(List::of)
                        .toList())
                    && holds(slots.inputs(), inputs);
            })
            .findFirst()
            .map(recipe -> ref(category, recipe));
    }

    /**
     * Every stack list NEI shows has a slot of its own here, and no item slot is left over. NEI shows a fluid as
     * NTM's icon item or a FluidDisplay / IngredientCarrier stack.
     */
    private static boolean holds(final List<PositionedStack> slots,
        final List<? extends List<net.minecraft.world.item.ItemStack>> shown) {
        final List<PositionedStack> left = new ArrayList<>(slots);
        final List<PositionedStack> fluids = new ArrayList<>(slots);
        left.removeIf(slot -> slot.fluid != null);
        fluids.removeIf(slot -> slot.fluid == null);
        boolean icons = false;
        for (final List<net.minecraft.world.item.ItemStack> stacks : shown) {
            if (stacks.isEmpty()) continue;
            final com.gtnhplanner.compat.mc.FluidStack icon = NtmFluidIcons.read(stacks.get(0));
            if (icon != null) {
                icons = true;
                if (!take(fluids, icon)) return false;
                continue;
            }
            final Fluid nf = neiFluid(stacks.get(0));
            if (nf != null) {
                icons = true;
                if (!takeFluid(fluids, nf)) return false;
                continue;
            }
            final ItemStack wanted = ItemStack.of(stacks.get(0));
            if (wanted == null) continue;
            boolean found = false;
            for (int i = 0; i < left.size() && !found; i++) {
                for (final ItemStack held : left.get(i).items) {
                    // The same item and, for a potion, a brew or a filled cell, the same kind.
                    if (held.getItem() == wanted.getItem() && held.variant()
                        .equals(wanted.variant())) {
                        left.remove(i);
                        found = true;
                        break;
                    }
                }
            }
            if (!found) return false;
        }
        return left.isEmpty() && (!icons || fluids.isEmpty());
    }

    /** Removes the first slot with this fluid regardless of amount; false when there is none. */
    private static boolean takeFluid(final List<PositionedStack> slots, final Fluid fluid) {
        for (int i = 0; i < slots.size(); i++) {
            final com.gtnhplanner.compat.mc.FluidStack held = slots.get(i).fluid;
            if (held.getFluid()
                .vanilla() == fluid.vanilla()) {
                slots.remove(i);
                return true;
            }
        }
        return false;
    }

    /** Removes the first slot with this much of this fluid; false when there is none. */
    private static boolean take(final List<PositionedStack> slots, final com.gtnhplanner.compat.mc.FluidStack fluid) {
        for (int i = 0; i < slots.size(); i++) {
            final com.gtnhplanner.compat.mc.FluidStack held = slots.get(i).fluid;
            if (held.amount == fluid.amount && held.getFluid()
                .vanilla() == fluid.getFluid()
                .vanilla()) {
                slots.remove(i);
                return true;
            }
        }
        return false;
    }

    // ---- the viewer's pages ----

    /** The recipes that make ({@code uses}: that take) an item or a fluid; false when there are none. */
    public static boolean show(final ItemStack stack, final boolean uses) {
        final IJeiRuntime jei = JeiAccess.runtime();
        if (jei == null || stack == null) return false;
        final RecipeIngredientRole role = uses ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT;
        final List<IFocus<?>> focuses = new ArrayList<>();
        if (stack.fluid() != null && stack.fluid()
            .getFluid()
            .isIngredient()) {
            final IFocus<?> focus = JeiIngredients.focus(
                role,
                stack.fluid()
                    .getFluid()
                    .getName());
            if (focus != null) focuses.add(focus);
        } else if (stack.fluid() != null) {
            fluidFocus(
                jei.getJeiHelpers()
                    .getPlatformFluidHelper(),
                role,
                stack.fluid()).ifPresent(focuses::add);
            // NTM Continuum's pages hold an icon item instead of the fluid. JEI shows what matches either.
            final net.minecraft.world.item.ItemStack icon = NtmFluidIcons.of(
                stack.fluid()
                    .getFluid()
                    .vanilla());
            if (!icon.isEmpty()) focuses.add(
                jei.getJeiHelpers()
                    .getFocusFactory()
                    .createFocus(role, VanillaTypes.ITEM_STACK, icon));
            //#if <26.1.2
            // Tech Reborn's pages hold a filled cell where a card shows its fluid.
            final net.minecraft.world.item.ItemStack cell = com.gtnhplanner.compat.mc.ModVariants.cell(
                stack.fluid()
                    .getFluid()
                    .vanilla());
            if (!cell.isEmpty() && toldApart(jei, cell)) focuses.add(
                jei.getJeiHelpers()
                    .getFocusFactory()
                    .createFocus(role, VanillaTypes.ITEM_STACK, cell));
            //#endif
        } else focuses.add(
            jei.getJeiHelpers()
                .getFocusFactory()
                .createFocus(role, VanillaTypes.ITEM_STACK, stack.vanilla()));
        if (focuses.isEmpty()) return false;
        if (jei.getRecipeManager()
            .createRecipeCategoryLookup()
            .limitFocus(focuses)
            .get()
            .findAny()
            .isEmpty()) return false;
        jei.getRecipesGui()
            .show(focuses);
        return true;
    }

    //#if <26.1.2
    /** Whether the viewer tells this cell from an empty one; the Forge port's does not, and its pages list fluids. */
    private static boolean toldApart(final IJeiRuntime jei, final net.minecraft.world.item.ItemStack cell) {
        final var helper = jei.getIngredientManager()
            .getIngredientHelper(VanillaTypes.ITEM_STACK);
        return !helper.getUniqueId(cell, mezz.jei.api.ingredients.subtypes.UidContext.Ingredient)
            .equals(
                helper.getUniqueId(
                    new net.minecraft.world.item.ItemStack(cell.getItem()),
                    mezz.jei.api.ingredients.subtypes.UidContext.Ingredient));
    }
    //#endif

    private static <T> Optional<IFocus<?>> fluidFocus(final IPlatformFluidHelper<T> helper,
        final RecipeIngredientRole role, final FluidStack fluid) {
        final IIngredientTypeWithSubtypes<net.minecraft.world.level.material.Fluid, T> type = helper
            .getFluidIngredientType();
        final IJeiRuntime jei = JeiAccess.runtime();
        return jei.getIngredientManager()
            .getAllIngredients(type)
            .stream()
            .filter(v -> type.getBase(v) == fluid.getFluid()
                .vanilla())
            .findFirst()
            .map(
                v -> jei.getJeiHelpers()
                    .getFocusFactory()
                    .createFocus(role, type, v));
    }

    /** The screen the recipe page was opened over, or null when none is open. */
    public static com.gtnhplanner.compat.mc.GuiScreen parentScreen() {
        final IJeiRuntime jei = JeiAccess.runtime();
        if (jei == null) return null;
        final var page = jei.getRecipesGui();
        final Object under = behind(page);
        // JEI forgets the screen under its page only when the page itself is closed, not when another takes its place.
        final Object now = com.gtnhplanner.compat.mc.McOverlay.beneath();
        if (under != now && now != page) return null;
        return under instanceof final com.gtnhplanner.compat.mc.McScreen planner
            ? (com.gtnhplanner.compat.mc.GuiScreen) planner.gui()
            : null;
    }

    /** The screen a recipe page lies over. JEI 15.20, which many 1.20.1 packs ship, keeps it but has no getter. */
    private static Object behind(final mezz.jei.api.runtime.IRecipesGui gui) {
        try {
            return gui.getParentScreen()
                .orElse(null);
        } catch (final NoSuchMethodError e) {
            try {
                final java.lang.reflect.Field kept = gui.getClass()
                    .getDeclaredField("parentScreen");
                kept.setAccessible(true);
                return kept.get(gui);
            } catch (final ReflectiveOperationException | RuntimeException none) {
                return null;
            }
        }
    }

    /** Whether the viewer's search box has the keys. */
    public static boolean searchFocused() {
        final IJeiRuntime jei = JeiAccess.runtime();
        return jei != null && jei.getIngredientListOverlay()
            .hasKeyboardFocus();
    }

    /** A category's whole list, by its id. */
    public static boolean browse(final String uid) {
        final Optional<IRecipeCategory<?>> category = category(uid);
        if (category.isEmpty()) return false;
        JeiAccess.runtime()
            .getRecipesGui()
            .showTypes(
                List.of(
                    category.get()
                        .getRecipeType()));
        return true;
    }

    /** Whether a key is the viewer's "show recipes" ({@code uses}: "show uses") bind. */
    public static boolean isLookupKey(final int keyCode, final boolean uses) {
        final IJeiRuntime jei = JeiAccess.runtime();
        if (jei == null || keyCode == 0) return false;
        try {
            final var keys = jei.getKeyMappings();
            return matches(uses ? keys.getShowUses() : keys.getShowRecipe(), keyCode);
        } catch (final RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** Whether a key is the viewer's bookmark bind. */
    public static boolean isBookmarkKey(final int keyCode) {
        final IJeiRuntime jei = JeiAccess.runtime();
        if (jei == null || keyCode == 0) return false;
        try {
            return matches(
                jei.getKeyMappings()
                    .getBookmark(),
                keyCode);
        } catch (final RuntimeException | LinkageError e) {
            return false;
        }
    }

    private static boolean matches(final IJeiKeyMapping key, final int keyCode) {
        //#if >=26.3
        return key.isActiveAndMatches(InputConstants.Type.KEYBOARD.getOrCreate(keyCode));
        //#else
        return key.isActiveAndMatches(InputConstants.Type.KEYSYM.getOrCreate(keyCode));
        //#endif
    }

    /**
     * The bookmark key on an item or fluid: bookmarks it, or takes its bookmark away, as NEI's does. False when the
     * viewer did not take it.
     */
    public static boolean bookmark(final ItemStack stack) {
        final IJeiRuntime jei = JeiAccess.runtime();
        if (jei == null || stack == null) return false;
        try {
            final var bookmarks = jei.getBookmarkManager();
            return typed(stack).map(typed -> bookmarks.contains(typed) ? bookmarks.remove(typed) : bookmarks.add(typed))
                .orElse(false);
        } catch (final RuntimeException | LinkageError e) {
            // An older viewer without a bookmark manager in its API.
            return false;
        }
    }

    /** A board item or fluid as the viewer's own ingredient. */
    static Optional<ITypedIngredient<?>> typed(final ItemStack stack) {
        final IJeiRuntime jei = JeiAccess.runtime();
        if (jei == null || stack == null) return Optional.empty();
        final FluidStack fluid = stack.fluid();
        if (fluid != null) {
            // Another mod's ingredient (a chemical, say) is kept as that mod's own type.
            if (fluid.getFluid()
                .isIngredient()) {
                final IFocus<?> focus = JeiIngredients.focus(
                    RecipeIngredientRole.OUTPUT,
                    fluid.getFluid()
                        .getName());
                return focus == null ? Optional.empty() : Optional.of(focus.getTypedValue());
            }
            return typedFluid(
                jei,
                jei.getJeiHelpers()
                    .getPlatformFluidHelper(),
                fluid);
        }
        final net.minecraft.world.item.ItemStack vanilla = stack.vanilla();
        if (vanilla.isEmpty()) return Optional.empty();
        return jei.getIngredientManager()
            .createTypedIngredient(VanillaTypes.ITEM_STACK, vanilla)
            .map(t -> t);
    }

    private static <T> Optional<ITypedIngredient<?>> typedFluid(final IJeiRuntime jei,
        final IPlatformFluidHelper<T> helper, final FluidStack fluid) {
        final IIngredientTypeWithSubtypes<net.minecraft.world.level.material.Fluid, T> type = helper
            .getFluidIngredientType();
        return jei.getIngredientManager()
            .getAllIngredients(type)
            .stream()
            .filter(v -> type.getBase(v) == fluid.getFluid()
                .vanilla())
            .findFirst()
            .flatMap(
                v -> jei.getIngredientManager()
                    .createTypedIngredient(type, v))
            .map(t -> t);
    }
}
