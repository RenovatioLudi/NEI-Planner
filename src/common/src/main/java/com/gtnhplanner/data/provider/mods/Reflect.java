package com.gtnhplanner.data.provider.mods;

/**
 * Reads another mod's objects without compiling against it. Only mods' own members: Minecraft's are obfuscated on
 * 1.20.1, so read those through the vanilla types.
 */
public final class Reflect {

    private Reflect() {}

    /** A public field, else a public method without parameters, of that name; null when there is none or it fails. */
    public static Object get(final Object target, final String name) {
        if (target == null) return null;
        try {
            try {
                final var field = target.getClass()
                    .getField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (final NoSuchFieldException e) {
                final var method = target.getClass()
                    .getMethod(name);
                method.setAccessible(true);
                return method.invoke(target);
            }
        } catch (final ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** {@link #get} for a number; {@code missing} when there is none. */
    public static double number(final Object target, final String name, final double missing) {
        return get(target, name) instanceof final Number n ? n.doubleValue() : missing;
    }
}
