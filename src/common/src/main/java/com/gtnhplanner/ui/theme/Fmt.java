package com.gtnhplanner.ui.theme;

import com.gtnhplanner.power.Energy;
import com.gtnhplanner.ui.PlannerSettings;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.StringJoiner;

import javax.annotation.Nullable;

/** Number and rate formatting for the board, following Factory Flow's rules so both apps read the same. */
public final class Fmt {

    /**
     * The board's rate unit, a clock (the key's fifth setting, EU, is BoardSession.energyView). Rates are stored per
     * second; this converts and labels them.
     */
    public enum RateUnit {

        TICK("/t", 1.0 / 20.0),
        SECOND("/s", 1.0),
        MINUTE("/min", 60.0),
        HOUR("/hr", 3600.0);

        public final String suffix;
        public final double perSecond;

        RateUnit(final String suffix, final double perSecond) {
            this.suffix = suffix;
            this.perSecond = perSecond;
        }
    }

    private static final String[] SUFFIXES = { "", "k", "M", "G", "T", "P" };

    private Fmt() {}

    /** Below this a number is the solver's round-off and is shown as 0. */
    private static final double NOTHING = 1e-6;

    /**
     * Compact number: exact 0 (or round-off below a millionth) prints "0"; below 1 keeps 2 significant digits;
     * otherwise 2 decimals (1 from 100, none from 1000 before the suffix steps in) with trailing zeros dropped, then
     * k, M, G... e.g. 6930 -> "6.93k".
     */
    public static String compact(final double value) {
        if (value == 0 || Double.isNaN(value)) return "0";
        final String sign = value < 0 ? "-" : "";
        double v = Math.abs(value);
        // Below a millionth is the solver's round-off, not a rate: it reads as nothing.
        if (v < NOTHING) return "0";
        if (v < 1) return sign + strip(new BigDecimal(v).round(new java.math.MathContext(2)));
        int tier = 0;
        while (v >= 1000 && tier < SUFFIXES.length - 1) {
            v /= 1000;
            tier++;
        }
        // Rounding up across a boundary (999.999 -> 1000) moves to the next suffix.
        int decimals = v >= 100 ? 1 : 2;
        BigDecimal rounded = BigDecimal.valueOf(v)
            .setScale(decimals, RoundingMode.HALF_UP);
        if (rounded.compareTo(BigDecimal.valueOf(1000)) >= 0 && tier < SUFFIXES.length - 1) {
            tier++;
            rounded = BigDecimal.valueOf(v / 1000)
                .setScale(2, RoundingMode.HALF_UP);
        }
        return sign + strip(rounded) + SUFFIXES[tier];
    }

    /**
     * At most three significant figures, then k, M, G...: for numbers that must fit a small space whole, like a
     * zoomed-out drawer ("167", "33.3", "33.3k"). Below 1 it keeps two, as {@link #compact} does.
     */
    public static String brief(final double value) {
        if (value == 0 || Double.isNaN(value)) return "0";
        final String sign = value < 0 ? "-" : "";
        double v = Math.abs(value);
        // Below a millionth is the solver's round-off, not a rate: it reads as nothing.
        if (v < NOTHING) return "0";
        if (v < 1) return sign + strip(new BigDecimal(v).round(new java.math.MathContext(2)));
        int tier = 0;
        // 999.5 and up rounds to 1000, which reads as the next suffix.
        while (v >= 999.5 && tier < SUFFIXES.length - 1) {
            v /= 1000;
            tier++;
        }
        return sign + strip(new BigDecimal(v).round(new java.math.MathContext(3))) + SUFFIXES[tier];
    }

    /** A per-second rate in the given unit, e.g. "900/hr"; fluids get " L" before the unit ("180k L/hr"). */
    public static String rate(final double perSecond, final RateUnit unit, final boolean fluid) {
        final String number = compact(perSecond * unit.perSecond);
        return fluid ? number + " L" + unit.suffix : number + unit.suffix;
    }

    /**
     * Solved machine count, Factory Flow style: "0"; "<0.001"; 3 decimals under 1, 2 under 10, 1 under 100, trailing
     * zeros dropped; 100 or more rounds up to a whole number (you cannot build part of a machine at that scale).
     */
    public static String machines(final double count) {
        if (count <= 0) return "0";
        if (count < 0.001) return "<0.001";
        if (count >= 100) return Long.toString((long) Math.ceil(count - 1e-9));
        final int decimals = count < 1 ? 3 : count < 10 ? 2 : 1;
        return strip(
            BigDecimal.valueOf(count)
                .setScale(decimals, RoundingMode.HALF_UP));
    }

    // region Power
    // A figure is in the machine's own unit until the power key asks for FE or AE. EU, HE and FE convert at the mods'
    // default rates: GregTech CEu 4 FE an EU, NTM 5 HE an FE, AE2 2 FE an AE. SU, mana, source and flux never convert.

    /** What the power key shows. */
    public enum PowerKey {

        EU("EU/t"),
        AMPS("Amps"),
        FE("FE/t"),
        AE("AE/t");

        public final String label;

        PowerKey(final String label) {
            this.label = label;
        }
    }

    /** Whether EU, HE and FE are all being read in one unit, FE or AE. */
    public static boolean converted() {
        final PowerKey key = PlannerSettings.powerKey();
        return key == PowerKey.FE || key == PowerKey.AE;
    }

    /** An amount of energy (or a draw a tick) as the power key reads it. */
    public static double energy(final double amount, final Energy.Unit unit) {
        if (!unit.electric() || !converted()) return amount;
        final double fe = switch (unit) {
            case EU -> amount * 4;
            case HE -> amount / 5;
            default -> amount;
        };
        return PlannerSettings.powerKey() == PowerKey.AE ? fe / 2 : fe;
    }

    /** "EU", "HE", "FE", "AE", "SU", "mana", "source" or "flux". */
    public static String energyName(final Energy.Unit unit) {
        if (unit.electric() && converted()) return PlannerSettings.powerKey() == PowerKey.AE ? "AE" : "FE";
        return unit.label;
    }

    /** The unit after a draw a tick, with its space: " EU/t"; stress says " SU" alone. */
    public static String powerUnit(final Energy.Unit unit) {
        return " " + energyName(unit) + (unit == Energy.Unit.SU ? "" : "/t");
    }

    /** A draw a tick without its unit, compact, e.g. "6.93k". */
    public static String power(final double perTick, final Energy.Unit unit) {
        return compact(energy(perTick, unit));
    }

    /**
     * A flow (per second) as the number it is read as: a tick for EU, HE, FE and SU, in the board's unit for items,
     * fluids, mana, source and flux.
     */
    public static double shown(final double perSecond, @Nullable final String resourceKey, final RateUnit unit) {
        final Energy.Unit energy = Energy.Unit.of(resourceKey);
        return energy == null || energy.amount() ? perSecond * unit.perSecond : energy(perSecond / 20, energy);
    }

    /** What follows {@link #shown}: " EU/t", " SU", " mana/s", " L/s" or "/s". */
    public static String flowUnit(@Nullable final String resourceKey, final RateUnit unit, final boolean fluid) {
        final Energy.Unit energy = Energy.Unit.of(resourceKey);
        if (energy == null) return (fluid ? " L" : "") + unit.suffix;
        return energy.amount() ? " " + energy.label + unit.suffix : powerUnit(energy);
    }

    /** A flow with its unit, power a tick. */
    public static String flow(final double perSecond, @Nullable final String resourceKey, final RateUnit unit,
        final boolean fluid) {
        return compact(shown(perSecond, resourceKey, unit)) + flowUnit(resourceKey, unit, fluid);
    }

    /**
     * A rate where the flow may be power: as {@link #flow}, except that EU and HE are only read a tick in FE or AE; in
     * EU or amps they read as any rate does.
     */
    public static String rate(final double perSecond, final RateUnit unit, final boolean fluid,
        @Nullable final String resourceKey) {
        final Energy.Unit energy = Energy.Unit.of(resourceKey);
        final boolean plain = (energy == Energy.Unit.EU || energy == Energy.Unit.HE) && !converted();
        return plain ? rate(perSecond, unit, fluid) : flow(perSecond, resourceKey, unit, fluid);
    }

    /** A plan's draw a tick, by unit, as one line: one figure in FE or AE, else each apart; "" for none. */
    public static String powers(final Map<Energy.Unit, Double> drawn, final String gap) {
        double all = 0;
        final StringJoiner apart = new StringJoiner(gap);
        for (final Map.Entry<Energy.Unit, Double> e : drawn.entrySet()) {
            final Energy.Unit unit = e.getKey();
            if (unit.electric() && converted()) all += energy(e.getValue(), unit);
            else if (e.getValue() > 0) apart.add(compact(e.getValue()) + powerUnit(unit));
        }
        if (all <= 0) return apart.toString();
        final String one = compact(all) + powerUnit(Energy.Unit.EU);
        return apart.length() == 0 ? one : one + gap + apart;
    }

    // endregion

    /**
     * The rate key's EU reading (the website's rate-unit.ts energyPerUnit): the EU spent on each unit a flow carries,
     * {@code euPerTick} of draw over {@code perSecond} of it. Scale-free (machine count and parallels cancel) but not
     * tier-free: a regular overclock doubles it per step, a perfect one leaves it flat. NaN when nothing flows, so the
     * row keeps its rate instead of reading infinity.
     */
    public static double euEach(final double euPerTick, final double perSecond) {
        if (!Double.isFinite(euPerTick) || !Double.isFinite(perSecond) || perSecond <= 1e-12) return Double.NaN;
        return Math.max(0, euPerTick) * 20 / perSecond;
    }

    /** The unit the EU reading wears, as the website's: per item, or per litre for a fluid; HE for NTM's machines. */
    public static String euEachSuffix(final boolean fluid, final Energy.Unit unit) {
        return " " + energyName(unit) + (fluid ? "/L" : "/Item");
    }

    private static String strip(final BigDecimal value) {
        final BigDecimal stripped = value.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0)
            .toPlainString() : stripped.toPlainString();
    }
}
