package com.gtnhplanner.power;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** The website's number formats (sources/helpers.ts), kept apart so the power maths can be tested without the game. */
public final class Numbers {

    /**
     * {@code Intl.NumberFormat("en-US", { maximumFractionDigits: 2 })}: grouping commas, at most two decimals,
     * halves away from zero. Like ICU it rounds the shortest decimal that round-trips the double, not its exact
     * binary value: 2.485 (stored as 2.48499999...) shows as "2.49", as on the website.
     */
    public static String number(final double value) {
        if (Double.isNaN(value)) return "NaN";
        if (Double.isInfinite(value)) return value > 0 ? "∞" : "-∞";
        // Intl keeps the sign of a negative zero; BigDecimal has none.
        if (value == 0) return 1 / value < 0 ? "-0" : "0";
        final DecimalFormat format = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US));
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(new BigDecimal(Double.toString(value)));
    }

    /** {@link #number} with G and M past a billion and a million; "-" when not finite. */
    public static String formatAmount(final double value) {
        if (!Double.isFinite(value)) return "-";
        if (Math.abs(value) >= 1_000_000_000) return number(value / 1_000_000_000) + "G";
        if (Math.abs(value) >= 1_000_000) return number(value / 1_000_000) + "M";
        return number(value);
    }

    private Numbers() {}
}
