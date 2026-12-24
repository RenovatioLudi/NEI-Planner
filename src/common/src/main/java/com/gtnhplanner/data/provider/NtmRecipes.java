package com.gtnhplanner.data.provider;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads what HBM's Nuclear Tech Mod keeps on its recipe objects and JEI's slots do not show: times, draws and chances.
 * By reflection, so the planner needs neither NTM Continuum nor NTM NEXT to build or run.
 */
final class NtmRecipes {

    private NtmRecipes() {}

    /** An item a craft may give: {@code chance} of it, 0 to 1. */
    record Chanced(net.minecraft.world.item.ItemStack stack, float chance) {}

    /**
     * @param duration        ticks, 0 when the recipe gives none
     * @param power           HE/t, 0 when it gives none
     * @param productivity    a crystallizer's chance per effect level to keep its input
     * @param operations      the operations of a gas centrifuge cascade, 1 otherwise
     * @param highSpeed       whether it only runs in an upgraded gas centrifuge
     * @param sawdust         the chance of a sawmill's sawdust, 1 when it has none
     * @param outputs         its item outputs with their chances, or null when every one is certain
     */
    record Read(int duration, long power, float productivity, long operations, boolean highSpeed, float sawdust,
        List<Chanced> outputs) {}

    static Read read(final Object raw) {
        // Some pages wrap the recipe with what they were listed under.
        Object recipe = raw;
        if (get(raw, "duration") == null && get(raw, "outputItem") == null) {
            final Object inner = get(raw, "recipe");
            if (inner != null) recipe = inner;
        }
        long duration = number(get(recipe, "duration"), 0).longValue();
        Object power = get(recipe, "power");
        if (power == null) power = get(recipe, "consumption");
        if (power == null) power = get(recipe, "consumptionPerTick");
        long he = number(power, 0).longValue();
        long operations = 1;
        // NTM NEXT's gas centrifuge pages are whole cascades: every step's operations add up.
        if (get(raw, "steps") instanceof final List<?> steps) {
            duration = 0;
            operations = 0;
            for (final Object step : steps) {
                final Object one = get(step, "recipe");
                final long times = number(get(step, "operations"), 1).longValue();
                operations += times;
                duration += times * number(get(one, "duration"), 0).longValue();
                he = number(get(one, "power"), 0).longValue();
            }
        }
        return new Read(
            (int) Math.min(Integer.MAX_VALUE, duration),
            he,
            number(get(recipe, "productivity"), 0).floatValue(),
            Math.max(1, operations),
            Boolean.TRUE.equals(get(raw, "requiresUpgrade")) || Boolean.TRUE.equals(get(recipe, "highSpeed")),
            number(get(recipe, "sawdustChance"), 1).floatValue(),
            chances(recipe));
    }

    private static List<Chanced> chances(final Object recipe) {
        final List<Chanced> out = new ArrayList<>();
        boolean uncertain = false;
        // NTM NEXT: one weighted list a slot. Continuum's custom machines: stacks with their chance.
        for (final Object slot : list(get(recipe, "outputItems"))) {
            if (slot instanceof net.minecraft.world.item.ItemStack stack) {
                out.add(new Chanced(stack, 1f));
            } else if (get(slot, "unwrap") instanceof final List<?> weighted) {
                uncertain |= weighted(out, weighted, "value");
            } else {
                uncertain |= chanced(out, slot);
            }
        }
        // Continuum's generic recipes: stacks, a chance table and, for the first, a weighted choice.
        final List<?> items = list(get(recipe, "outputItem"));
        for (int i = 0; out.isEmpty() && i < items.size(); i++) {
            final List<?> choices = i == 0 ? list(get(recipe, "outputChoices")) : List.of();
            if (!choices.isEmpty()) {
                final List<Chanced> picked = new ArrayList<>();
                uncertain |= weighted(picked, choices, "stack");
                for (int k = 1; k < items.size(); k++) uncertain |= add(picked, items.get(k), chance(recipe, k));
                return uncertain ? picked : null;
            }
        }
        if (out.isEmpty()) {
            // Crystallizer rows carry their own chance; the rest a table.
            final Object own = get(recipe, "chance");
            for (int i = 0; i < items.size(); i++)
                uncertain |= add(out, items.get(i), i == 0 && own instanceof final Float f ? f : chance(recipe, i));
        }
        // SILEX weighs its outputs, the anvil gives each a chance. Continuum's anvil calls the list "output".
        if (out.isEmpty()) {
            List<?> outputs = list(get(recipe, "outputs"));
            if (outputs.isEmpty()) outputs = list(get(recipe, "output"));
            if (!outputs.isEmpty() && get(outputs.get(0), "weight") != null)
                uncertain |= weighted(out, outputs, "stack");
            else for (final Object o : outputs) uncertain |= chanced(out, o);
        }
        return uncertain && !out.isEmpty() ? out : null;
    }

    /** Adds each entry at its share of the weights; true when any is less than certain. */
    private static boolean weighted(final List<Chanced> out, final List<?> entries, final String stackName) {
        double total = 0;
        for (final Object e : entries) total += number(get(e, "weight"), 0).doubleValue();
        boolean uncertain = entries.size() > 1;
        for (final Object e : entries) {
            final double weight = number(get(e, "weight"), 0).doubleValue();
            if (total > 0) uncertain |= add(out, get(e, stackName), (float) (weight / total));
        }
        return uncertain;
    }

    private static boolean chanced(final List<Chanced> out, final Object entry) {
        return add(out, get(entry, "stack"), number(get(entry, "chance"), 1).floatValue());
    }

    private static boolean add(final List<Chanced> out, final Object stack, final float chance) {
        if (!(stack instanceof net.minecraft.world.item.ItemStack item) || item.isEmpty() || chance <= 0) return false;
        out.add(new Chanced(item, Math.min(1f, chance)));
        return chance < 1f;
    }

    private static float chance(final Object recipe, final int index) {
        try {
            final Method m = recipe.getClass()
                .getMethod("getChance", int.class);
            m.setAccessible(true);
            return number(m.invoke(recipe, index), 1).floatValue();
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return 1f;
        }
    }

    private static Number number(final Object value, final Number missing) {
        return value instanceof final Number n ? n : missing;
    }

    private static List<?> list(final Object value) {
        if (value instanceof final List<?> l) return l;
        if (value == null || !value.getClass()
            .isArray()) return List.of();
        final List<Object> out = new ArrayList<>();
        for (int i = 0; i < Array.getLength(value); i++) out.add(Array.get(value, i));
        return out;
    }

    /** A public field, else a public method without parameters, of that name; null when there is none. */
    private static Object get(final Object target, final String name) {
        if (target == null) return null;
        try {
            final Field field = target.getClass()
                .getField(name);
            field.setAccessible(true);
            return field.get(target);
        } catch (final ReflectiveOperationException | RuntimeException none) {
            try {
                final Method method = target.getClass()
                    .getMethod(name);
                method.setAccessible(true);
                return method.invoke(target);
            } catch (final ReflectiveOperationException | RuntimeException missing) {
                return null;
            }
        }
    }
}
