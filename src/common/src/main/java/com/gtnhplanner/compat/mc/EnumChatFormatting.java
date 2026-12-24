package com.gtnhplanner.compat.mc;

import java.util.regex.Pattern;

/** 1.7.10's formatting codes, which modern text still reads inside strings. */
public enum EnumChatFormatting {

    BLACK('0'), DARK_BLUE('1'), DARK_GREEN('2'), DARK_AQUA('3'), DARK_RED('4'), DARK_PURPLE('5'), GOLD('6'), GRAY('7'),
    DARK_GRAY('8'), BLUE('9'), GREEN('a'), AQUA('b'), RED('c'), LIGHT_PURPLE('d'), YELLOW('e'), WHITE('f'),
    OBFUSCATED('k'), BOLD('l'), STRIKETHROUGH('m'), UNDERLINE('n'), ITALIC('o'), RESET('r');

    private static final Pattern CODES = Pattern.compile("(?i)§[0-9a-fk-or]");

    private final String code;

    EnumChatFormatting(final char c) {
        code = "§" + c;
    }

    @Override
    public String toString() {
        return code;
    }

    public static String getTextWithoutFormattingCodes(final String text) {
        return text == null ? null : CODES.matcher(text)
            .replaceAll("");
    }
}
