package com.gtnhplanner.mui.utils;

/**
 * The number boxes' arithmetic: + - * / % ^, brackets and SI prefixes (1.5k, 2M, 250m), as ModularUI reads them.
 */
public final class MathUtils {

    private MathUtils() {}

    public static int roundToClosestInt(final double v) {
        return safeInt(Math.round(v));
    }

    public static int safeInt(final long v) {
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, v));
    }

    public static ParseResult parseExpression(final String expression, final double defaultValue) {
        if (expression == null || expression.isEmpty()) return ParseResult.success(defaultValue);
        try {
            final Parser p = new Parser(expression);
            final double v = p.sum();
            p.skip();
            if (p.at < p.s.length() || Double.isNaN(v) || Double.isInfinite(v)) return ParseResult.failure();
            return ParseResult.success(v);
        } catch (final RuntimeException e) {
            return ParseResult.failure();
        }
    }

    private static final class Parser {

        private final String s;
        private int at;

        Parser(final String s) {
            this.s = s;
        }

        void skip() {
            while (at < s.length() && s.charAt(at) == ' ') at++;
        }

        private boolean take(final char c) {
            skip();
            if (at < s.length() && s.charAt(at) == c) {
                at++;
                return true;
            }
            return false;
        }

        double sum() {
            double v = product();
            while (true) {
                if (take('+')) v += product();
                else if (take('-')) v -= product();
                else return v;
            }
        }

        private double product() {
            double v = unary();
            while (true) {
                if (take('*')) v *= unary();
                else if (take('/')) v /= unary();
                else if (take('%')) v %= unary();
                else return v;
            }
        }

        private double unary() {
            if (take('-')) return -unary();
            if (take('+')) return unary();
            final double base = atom();
            return take('^') ? Math.pow(base, unary()) : base;
        }

        private double atom() {
            double v;
            if (take('(')) {
                v = sum();
                if (!take(')')) throw new IllegalArgumentException("unclosed bracket");
            } else {
                skip();
                final int from = at;
                while (at < s.length() && (Character.isDigit(s.charAt(at)) || s.charAt(at) == '.')) at++;
                // 1.25E-4 is a power of ten, as ModularUI reads it and as a small rate is written into its box; an E
                // with no number after it is exa.
                if (at > from && at < s.length() && (s.charAt(at) == 'e' || s.charAt(at) == 'E')) {
                    int digits = at + 1;
                    if (digits < s.length() && (s.charAt(digits) == '+' || s.charAt(digits) == '-')) digits++;
                    final int first = digits;
                    while (digits < s.length() && Character.isDigit(s.charAt(digits))) digits++;
                    if (digits > first) at = digits;
                }
                v = Double.parseDouble(s.substring(from, at));
            }
            skip();
            if (at < s.length()) {
                final double k = switch (s.charAt(at)) {
                    case 'n' -> 1e-9;
                    case 'u', 'µ' -> 1e-6;
                    case 'm' -> 1e-3;
                    case 'k' -> 1e3;
                    case 'M' -> 1e6;
                    case 'G' -> 1e9;
                    case 'T' -> 1e12;
                    case 'P' -> 1e15;
                    case 'E' -> 1e18;
                    default -> 0;
                };
                if (k != 0) {
                    at++;
                    v *= k;
                }
            }
            return v;
        }
    }
}
