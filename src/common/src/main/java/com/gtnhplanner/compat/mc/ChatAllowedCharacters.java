package com.gtnhplanner.compat.mc;

/** 1.7.10's rule for what a text box takes. (Its method names are vanilla's, misspelling included.) */
public final class ChatAllowedCharacters {

    private ChatAllowedCharacters() {}

    public static boolean isAllowedCharacter(final char c) {
        return c != 167 && c >= ' ' && c != 127;
    }

    public static String filerAllowedCharacters(final String text) {
        final StringBuilder out = new StringBuilder();
        for (final char c : text.toCharArray()) if (isAllowedCharacter(c)) out.append(c);
        return out.toString();
    }
}
