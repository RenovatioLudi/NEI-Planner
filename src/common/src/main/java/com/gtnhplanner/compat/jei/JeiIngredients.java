package com.gtnhplanner.compat.jei;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.alchemy.Potion;
//#if >=1.21.1
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
//#else
import net.minecraft.nbt.CompoundTag;
//#endif
//#if >=26.1.2
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif

import com.gtnhplanner.GtnhPlanner;
import com.gtnhplanner.compat.mc.Fluid;
import com.gtnhplanner.compat.mc.FluidStack;

import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.IIngredientTypeWithSubtypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;

/**
 * Ingredients of another mod's own JEI type (a Mekanism chemical), carried as fluids: their name is
 * {@code jei:<ingredient class>/<JEI's unique id>}, so a port's key is {@code fluid:jei:...}. Everything about them is
 * asked of JEI; no mod is on the compile path.
 */
public final class JeiIngredients {

    private record Known<T>(IIngredientType<T> type, T value) {}

    /** By name: what recipe slots showed, and the whole lists of the types a saved name asked for. */
    private static final Map<String, Known<?>> KNOWN = new HashMap<>();
    private static final Set<IIngredientType<?>> LISTED = new HashSet<>();

    private static final Pattern HASH = Pattern.compile("@[0-9a-f]+");
    /** Between a fluid's id and its potion's, in the name of a potion fluid JEI itself does not tell apart. */
    private static final String POTION = " potion:";

    private JeiIngredients() {}

    static void clear() {
        KNOWN.clear();
        LISTED.clear();
    }

    /** A listed ingredient that is neither item nor fluid, as a stack in mB; null without the viewer. */
    static <T> FluidStack read(final ITypedIngredient<T> typed) {
        final IJeiRuntime jei = JeiAccess.runtime();
        if (jei == null) return null;
        final IIngredientType<T> type = typed.getType();
        final T value = typed.getIngredient();
        final IIngredientHelper<T> helper = jei.getIngredientManager()
            .getIngredientHelper(type);
        final long amt = amount(helper, value);
        if (amt <= 0) return null;
        final String name = name(helper, type, value);
        KNOWN.putIfAbsent(name, new Known<>(type, value));
        return new FluidStack(Fluid.other(name), (int) Math.min(Integer.MAX_VALUE, amt));
    }

    private static String prefix(final IIngredientType<?> type) {
        return Fluid.OTHER + type.getIngredientClass()
            .getName() + "/";
    }

    static <T> String name(final IIngredientHelper<T> helper, final IIngredientType<T> type, final T value) {
        final Object uid = uid(helper, value);
        // JEI's id for a fluid with data of its own is the pair of fluid and data.
        final boolean pair = uid instanceof final List<?> parts && parts.size() == 2;
        // Immersive Engineering registers no potion fluid with JEI, so every potion would be one resource. Only where
        // JEI's id says nothing past the fluid itself: where it does, it also tells a splash potion from a drink.
        final boolean bare = uid instanceof net.minecraft.world.level.material.Fluid
            || ("fluid:" + registry(helper, value)).equals(uid);
        final String potion = bare ? potion(value) : null;
        if (potion != null) return prefix(type) + registry(helper, value) + POTION + potion;
        String id = String.valueOf(pair ? ((List<?>) uid).get(1) : uid);
        if (!pair && !HASH.matcher(id)
            .find()) return prefix(type) + id;
        // An object's own hash changes at every launch, so it is cut out. What is left of the id still says which
        // potion this is; the registry name in front keeps apart ingredients whose ids were nothing but a hash.
        id = HASH.matcher(id)
            .replaceAll("");
        return prefix(type) + registry(helper, value) + " " + id;
    }

    private static <T> String registry(final IIngredientHelper<T> helper, final T value) {
        //#if >=26.1.2
        return String.valueOf(helper.getIdentifier(value));
        //#else
        return String.valueOf(helper.getResourceLocation(value));
        //#endif
    }

    /** The id of the potion a fluid holds; null for none. */
    private static String potion(final Object value) {
        //#if >=1.21.1
        if (value instanceof final DataComponentHolder stack) {
            final PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
            if (contents != null && contents.potion()
                .isPresent())
                return String.valueOf(
                    BuiltInRegistries.POTION.getKey(
                        contents.potion()
                            .get()
                            .value()));
        }
        //#else
        // Forge's fluid stacks keep it in their tag.
        try {
            final Method own = value.getClass()
                .getMethod("getTag");
            own.setAccessible(true);
            Object got = own.invoke(value);
            if (got instanceof final java.util.Optional<?> opt) got = opt.orElse(null);
            if (got instanceof final CompoundTag tag && tag.contains("Potion"))
                return tag.getString("Potion");
        } catch (final ReflectiveOperationException | RuntimeException ignored) {}
        //#endif
        return null;
    }

    /** What JEI itself tells ingredients apart by. Its older string id leaves out the data of newer mods' potions. */
    private static <T> Object uid(final IIngredientHelper<T> helper, final T value) {
        //#if >=26.1.2
        return helper.getUid(value, UidContext.Ingredient);
        //#else
        try {
            return helper.getUid(value, UidContext.Ingredient);
        } catch (final NoSuchMethodError e) {
            return helper.getUniqueId(value, UidContext.Ingredient);
        }
        //#endif
    }

    /** The amount in mB; 1 for an ingredient that reports none, 0 when it explicitly reports <= 0. */
    private static <T> long amount(final IIngredientHelper<T> helper, final T value) {
        try {
            final long said = helper.getAmount(value);
            if (said > 0) return said;
        } catch (final NoSuchMethodError ignored) {}
        // Mekanism's helper does not say; its stacks do: getAmount, and amount from 26.1.
        for (final String method : new String[] { "getAmount", "amount" }) {
            try {
                final Method own = value.getClass()
                    .getMethod(method);
                own.setAccessible(true);
                if (own.invoke(value) instanceof final Number n) return Math.max(0, n.longValue());
            } catch (final ReflectiveOperationException | RuntimeException ignored) {}
        }
        return 1;
    }

    /** The ingredient a name stands for; null while the viewer is down or its mod is gone. */
    private static Known<?> known(final String name) {
        final IJeiRuntime jei = JeiAccess.runtime();
        if (jei != null && !KNOWN.containsKey(name)) {
            for (final IIngredientType<?> type : jei.getIngredientManager()
                .getRegisteredIngredientTypes())
                if (name.startsWith(prefix(type)) && LISTED.add(type)) list(jei.getIngredientManager(), type);
            if (!KNOWN.containsKey(name) && name.contains(POTION)) {
                try {
                    brew(
                        jei.getJeiHelpers()
                            .getPlatformFluidHelper(),
                        name);
                } catch (final RuntimeException | LinkageError e) {
                    GtnhPlanner.LOG.warn("Could not make {} again", name, e);
                }
            }
        }
        return KNOWN.get(name);
    }

    private static <T> void list(final IIngredientManager manager, final IIngredientType<T> type) {
        final IIngredientHelper<T> helper = manager.getIngredientHelper(type);
        for (final T value : manager.getAllIngredients(type))
            KNOWN.putIfAbsent(name(helper, type, value), new Known<>(type, value));
    }

    /** A potion fluid the viewer does not list, made again from its name. */
    private static <T> void brew(final IPlatformFluidHelper<T> fluids, final String name) {
        final IIngredientType<T> type = fluids.getFluidIngredientType();
        final int at = name.indexOf(POTION);
        if (!name.startsWith(prefix(type))) return;
        final String fluidId = name.substring(prefix(type).length(), at);
        final String potionId = name.substring(at + POTION.length());
        for (final net.minecraft.world.level.material.Fluid fluid : BuiltInRegistries.FLUID) {
            if (!fluidId.equals(String.valueOf(BuiltInRegistries.FLUID.getKey(fluid)))) continue;
            for (final Potion potion : BuiltInRegistries.POTION) {
                if (!potionId.equals(String.valueOf(BuiltInRegistries.POTION.getKey(potion)))) continue;
                //#if >=1.21.1
                final T value = fluids.create(
                    BuiltInRegistries.FLUID.wrapAsHolder(fluid),
                    fluids.bucketVolume(),
                    DataComponentPatch.builder()
                        .set(
                            DataComponents.POTION_CONTENTS,
                            new PotionContents(BuiltInRegistries.POTION.wrapAsHolder(potion)))
                        .build());
                //#else
                final CompoundTag tag = new CompoundTag();
                tag.putString("Potion", potionId);
                final T value = fluids.create(fluid, fluids.bucketVolume(), tag);
                //#endif
                KNOWN.put(name, new Known<>(type, value));
            }
        }
    }

    public static String displayName(final String name) {
        final Known<?> known = known(name);
        return known == null ? name.substring(name.indexOf('/') + 1) : displayName(JeiAccess.runtime(), known);
    }

    private static <T> String displayName(final IJeiRuntime jei, final Known<T> known) {
        return jei.getIngredientManager()
            .getIngredientHelper(known.type())
            .getDisplayName(known.value());
    }

    /** The viewer's name for a game fluid, for one with no translation of its own; null without the viewer. */
    public static String fluidName(final net.minecraft.world.level.material.Fluid fluid) {
        final IJeiRuntime jei = JeiAccess.runtime();
        if (jei == null) return null;
        try {
            return fluidName(
                jei,
                jei.getJeiHelpers()
                    .getPlatformFluidHelper()
                    .getFluidIngredientType(),
                fluid);
        } catch (final RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static <T> String fluidName(final IJeiRuntime jei,
        final IIngredientTypeWithSubtypes<net.minecraft.world.level.material.Fluid, T> type,
        final net.minecraft.world.level.material.Fluid fluid) {
        return jei.getIngredientManager()
            .getIngredientHelper(type)
            .getDisplayName(type.getDefaultIngredient(fluid));
    }

    /** Its main colour, 0xRRGGBB, or -1 when the viewer has none. */
    public static int color(final String name) {
        final Known<?> known = known(name);
        return known == null ? -1 : color(JeiAccess.runtime(), known);
    }

    private static <T> int color(final IJeiRuntime jei, final Known<T> known) {
        try {
            for (final int argb : jei.getIngredientManager()
                .getIngredientHelper(known.type())
                .getColors(known.value())) return argb & 0xFFFFFF;
        } catch (final RuntimeException | LinkageError ignored) {}
        return -1;
    }

    /** Its mod's own JEI picture, at 16 by 16. */
    //#if >=26.1.2
    public static void render(final GuiGraphicsExtractor g, final String name) {
    //#else
    public static void render(final GuiGraphics g, final String name) {
    //#endif
        final Known<?> known = known(name);
        if (known != null) draw(JeiAccess.runtime(), g, known);
    }

    //#if >=26.1.2
    private static <T> void draw(final IJeiRuntime jei, final GuiGraphicsExtractor g, final Known<T> known) {
    //#else
    private static <T> void draw(final IJeiRuntime jei, final GuiGraphics g, final Known<T> known) {
    //#endif
        final IIngredientManager manager = jei.getIngredientManager();
        // Normalized is a full bucket: a chemical's bar is as tall as its amount.
        manager.getIngredientRenderer(known.type())
            .render(
                g,
                manager.getIngredientHelper(known.type())
                    .normalizeIngredient(known.value()));
    }

    /** What the viewer's recipe and usage pages are asked for; null when the name is not known. */
    static IFocus<?> focus(final RecipeIngredientRole role, final String name) {
        final Known<?> known = known(name);
        return known == null ? null : focus(JeiAccess.runtime(), role, known);
    }

    private static <T> IFocus<T> focus(final IJeiRuntime jei, final RecipeIngredientRole role, final Known<T> known) {
        return jei.getJeiHelpers()
            .getFocusFactory()
            .createFocus(role, known.type(), known.value());
    }
}
