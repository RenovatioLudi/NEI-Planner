package com.gtnhplanner.mui.utils;

/** A typed expression's answer. */
public final class ParseResult {

    private final Value value;
    private final boolean success;

    private ParseResult(final Value value, final boolean success) {
        this.value = value;
        this.success = success;
    }

    static ParseResult success(final double v) {
        return new ParseResult(new Value(v), true);
    }

    static ParseResult failure() {
        return new ParseResult(null, false);
    }

    public boolean isSuccess() {
        return success;
    }

    public boolean hasValue() {
        return value != null;
    }

    public Value getResult() {
        return value;
    }

    public record Value(double number) {

        public Number getNumberValue() {
            return number;
        }
    }
}
