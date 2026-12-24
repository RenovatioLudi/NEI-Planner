package com.gtnhplanner.power;

import java.util.Locale;

import javax.annotation.Nullable;

/**
 * Energy of some unit as a resource: what a port holds. Per craft. A generator card's craft is one second, so its amount
 * is per second (twenty times EU/t), as every flow is; only the display turns EU, HE, FE and SU into a figure a tick.
 * Units never mix: each is a resource of its own.
 */
public final class Energy {

    /** The units, each with the drawer and overview key saved plans hold. */
    public enum Unit {

        EU("EU"),
        /** NTM's power. */
        HE("HE"),
        FE("FE"),
        /** Create's stress: a draw while the machine runs, never converted. */
        SU("SU"),
        /** Botania's mana, an amount a craft consumes, as source and flux are. */
        MANA("mana"),
        /** Ars Nouveau's source. */
        SOURCE("source"),
        /** Theurgy's mercury flux. */
        FLUX("flux");

        /** The unit as it follows a number. */
        public final String label;
        public final String key;

        Unit(final String label) {
            this.label = label;
            this.key = "power:" + name().toLowerCase(Locale.ROOT);
        }

        /** EU, HE and FE: read a tick, and converted by the power key. */
        public boolean electric() {
            return this == EU || this == HE || this == FE;
        }

        /** Mana, source and flux: counted a second, as items are. */
        public boolean amount() {
            return this == MANA || this == SOURCE || this == FLUX;
        }

        /** The resource's name. */
        public String title() {
            return amount() ? Character.toUpperCase(label.charAt(0)) + label.substring(1) : label;
        }

        /** The unit a resource key stands for, or null when it is no energy's. */
        @Nullable
        public static Unit of(@Nullable final String key) {
            if (key == null || !key.startsWith("power:")) return null;
            for (final Unit unit : values()) if (unit.key.equals(key)) return unit;
            return null;
        }
    }

    /** The website's power amber (its POWER button's text-amber-400). */
    public static final int AMBER = 0xFBBF24;

    public double perCraft;
    public final Unit unit;

    public Energy(final double perCraft, final Unit unit) {
        this.perCraft = perCraft;
        this.unit = unit;
    }

    public String key() {
        return unit.key;
    }
}
