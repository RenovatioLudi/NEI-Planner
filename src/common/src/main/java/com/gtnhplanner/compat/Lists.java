package com.gtnhplanner.compat;

import java.util.List;

/** Java 21's {@code List.getLast}, for the version that runs on Java 17. */
public final class Lists {

    private Lists() {}

    public static <T> T last(final List<T> list) {
        return list.get(list.size() - 1);
    }
}
