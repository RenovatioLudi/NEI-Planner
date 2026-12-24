package com.gtnhplanner.library;

import javax.annotation.Nullable;

/** The source's website account; signing in is not part of this port, so nobody is ever signed in. */
public final class Account {

    private Account() {}

    @Nullable
    public static String username() {
        return null;
    }

    @Nullable
    public static String userId() {
        return null;
    }

    @Nullable
    public static String accountId() {
        return null;
    }

    public static boolean signedIn() {
        return false;
    }
}
