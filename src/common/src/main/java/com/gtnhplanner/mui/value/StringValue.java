package com.gtnhplanner.mui.value;

/** The text a field writes into. */
public class StringValue {

    private String value;

    public StringValue(final String value) {
        this.value = value == null ? "" : value;
    }

    public String getValue() {
        return value;
    }

    public String getStringValue() {
        return value;
    }

    public void setStringValue(final String v) {
        value = v == null ? "" : v;
    }

    public void setValue(final String v) {
        setStringValue(v);
    }

    /** A value kept elsewhere. */
    public static final class Dynamic extends StringValue {

        private final java.util.function.Supplier<String> get;
        private final java.util.function.Consumer<String> set;

        public Dynamic(final java.util.function.Supplier<String> get, final java.util.function.Consumer<String> set) {
            super("");
            this.get = get;
            this.set = set;
        }

        @Override
        public String getValue() {
            return get.get();
        }

        @Override
        public String getStringValue() {
            return get.get();
        }

        @Override
        public void setStringValue(final String v) {
            set.accept(v);
        }
    }
}
