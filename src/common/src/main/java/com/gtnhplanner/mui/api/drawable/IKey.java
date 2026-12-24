package com.gtnhplanner.mui.api.drawable;

/** A line of text. */
@FunctionalInterface
public interface IKey {

    String get();

    static IKey str(final String s) {
        return () -> s;
    }

    static IKey dynamic(final java.util.function.Supplier<String> s) {
        return s::get;
    }
}
