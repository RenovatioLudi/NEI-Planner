package com.gtnhplanner.machines.gtceu;

/**
 * GregTech CEu Modern's tiers, overclocks and parallels, as its 7.5.3 source computes them (OverclockingLogic,
 * GTRecipeModifiers, EnergyContainerList). Pure maths: the game side reads the recipe, the machine and the coil.
 * Inputs and energy hatches are assumed to keep up, so parallels are only limited by voltage.
 */
public final class GtceuMachines {

    private GtceuMachines() {}

    /** The highest tier's index: ULV 0, LV 1 ... MAX 14. */
    public static final int MAX_TIER = 14;

    private static final int ULV = 0, LV = 1, MV = 2, LUV = 6;

    /** Which recipe modifiers a machine runs its recipes through. */
    public enum Kind {

        /** An electric single block: normal overclocks, no parallels. */
        SINGLE,
        /** A bronze steam machine: twice the time, no EU. */
        STEAM_LOW,
        /** A steel steam machine. */
        STEAM_HIGH,
        /** The steam grinder and oven: 8 at once in 1.5 times the time. */
        STEAM_MULTI,
        /** The assembly line, and any multiblock not listed: normal overclocks. */
        NORMAL,
        /** Distillation tower, implosion compressor, vacuum freezer: subtick overclocks. */
        SUBTICK,
        /** The large chemical reactor: perfect subtick overclocks. */
        PERFECT,
        /** GCYM and the mega vacuum freezer: parallel hatch, then subtick overclocks. */
        PARALLEL,
        /** The electric blast furnace. */
        EBF,
        /** Mega blast furnace and alloy blast smelter: parallel hatch, then the blast furnace's rules. */
        PARALLEL_EBF,
        CRACKER,
        PYROLYSE,
        MULTI_SMELTER,
        /** A fusion reactor, run at its own tier. */
        FUSION;

        public boolean multiblock() {
            return this != SINGLE && this != STEAM_LOW && this != STEAM_HIGH;
        }

        public boolean steam() {
            return this == STEAM_LOW || this == STEAM_HIGH || this == STEAM_MULTI;
        }

        /** Whether the machine has heating coils. */
        public boolean coil() {
            return this == EBF || this == PARALLEL_EBF || this == CRACKER || this == PYROLYSE || this == MULTI_SMELTER;
        }

        public boolean parallelHatch() {
            return this == PARALLEL || this == PARALLEL_EBF;
        }
    }

    /** The kind of a multiblock controller by its block's path ("electric_blast_furnace"). */
    public static Kind multiblock(final String path) {
        return switch (path) {
            case "steam_grinder", "steam_oven" -> Kind.STEAM_MULTI;
            case "distillation_tower", "implosion_compressor", "vacuum_freezer" -> Kind.SUBTICK;
            case "large_chemical_reactor" -> Kind.PERFECT;
            case "electric_blast_furnace" -> Kind.EBF;
            case "mega_blast_furnace", "alloy_blast_smelter" -> Kind.PARALLEL_EBF;
            case "cracker" -> Kind.CRACKER;
            case "pyrolyse_oven" -> Kind.PYROLYSE;
            case "multi_smelter" -> Kind.MULTI_SMELTER;
            case "large_maceration_tower", "large_chemical_bath", "large_centrifuge", "large_mixer",
                "large_electrolyzer", "large_electromagnet", "large_packer", "large_assembler",
                "large_circuit_assembler", "large_arc_smelter", "large_engraving_laser", "large_sifting_funnel",
                "large_autoclave", "large_material_press", "large_brewer", "large_cutter", "large_distillery",
                "large_extractor", "large_extruder", "large_solidifier", "large_wiremill",
                "mega_vacuum_freezer" -> Kind.PARALLEL;
            default -> path.endsWith("fusion_reactor") ? Kind.FUSION : Kind.NORMAL;
        };
    }

    /**
     * @param voltage  EU/t per amp before overclocking, 0 for a recipe that draws none
     * @param amperage amps
     * @param duration ticks
     * @param heat     the blast furnace temperature it needs, 0 when none
     * @param cwu      a computation recipe, whose overclocks cut 2.5% each instead of halving
     * @param startEu  the EU a fusion reactor has to store to start it, 0 when none
     */
    public record Recipe(long voltage, long amperage, int duration, int heat, boolean cwu, long startEu) {

        public static final Recipe NONE = new Recipe(0, 0, 1, 0, false, 0);

        public long eut() {
            return voltage * Math.max(1, amperage);
        }
    }

    /**
     * @param tier     the single block's tier, or the energy hatches' tier
     * @param amps     the energy hatches' amps (each hatch gives 2)
     * @param hatch    the parallel hatch's setting, 1 without one
     * @param coilHeat the coil's temperature
     * @param coilLevel the multi smelter's coil level
     * @param coilDiscount the multi smelter's coil energy discount
     * @param coilTier the cracker's and pyrolyse oven's coil tier
     */
    public record Setup(Kind kind, int tier, int amps, int hatch, int coilHeat, int coilLevel, int coilDiscount,
        int coilTier) {}

    /**
     * @param ticks    ticks per run
     * @param eut      EU/t of the whole machine
     * @param parallel crafts per run
     * @param ocs      overclocks done, which also boost chances
     * @param tierShort the machine's tier is too low for the recipe (its voltage, or a fusion reactor's storage)
     * @param cold     the coil is not hot enough
     * @param steam    mB of steam a tick, 0 on an electric machine
     */
    public record Run(int ticks, long eut, int parallel, int ocs, boolean tierShort, boolean cold, long steam) {}

    public static long voltage(final int tier) {
        return tier >= MAX_TIER ? Integer.MAX_VALUE : 8L << (2 * Math.max(0, tier));
    }

    /** The lowest tier whose voltage covers {@code v}. */
    public static int tierOf(final long v) {
        if (v > Integer.MAX_VALUE) return MAX_TIER;
        return v <= 8 ? ULV : (62 - Long.numberOfLeadingZeros(v - 1)) >> 1;
    }

    /** The highest tier whose voltage {@code v} reaches. */
    public static int floorTier(final long v) {
        return v < 32 ? ULV : Math.min(MAX_TIER, (60 - Long.numberOfLeadingZeros(v)) >> 1);
    }

    /** What a multiblock overclocks to with {@code amps} amps of hatches at {@code tier}. */
    public static long overclockVoltage(final int tier, final int amps) {
        long volts = voltage(tier) * Math.max(1, amps), a = Math.max(1, amps);
        if (a > 1) {
            if ((a & (a - 1)) != 0 || Long.numberOfTrailingZeros(a) % 2 == 0) a = 1;
            else if (a % 4 == 0) {
                while (a > 4) a /= 4;
                volts /= a;
            } else {
                volts /= a;
            }
        }
        // One amp of an odd sum runs at the tier below it.
        return a == 1 ? voltage(floorTier(volts)) : volts;
    }

    /** A multiblock's tier: two hatches or more give one tier above theirs. */
    public static int multiblockTier(final int tier, final int amps) {
        return floorTier(voltage(amps >= 4 ? Math.min(MAX_TIER, tier + 1) : tier));
    }

    /** The K each hatch tier above MV adds to a blast furnace's coil. */
    public static int heatBonus(final Kind kind, final int tier, final int amps) {
        return kind == Kind.EBF || kind == Kind.PARALLEL_EBF ? 100 * Math.max(0, multiblockTier(tier, amps) - MV) : 0;
    }

    /** Whether a fusion reactor of {@code tier} with all 16 energy hatches can store {@code startEu}. */
    public static boolean fusionHolds(final int tier, final long startEu) {
        return startEu <= 160_000_000L << Math.max(0, tier - LUV);
    }

    /**
     * How good a default a machine is for a new card, lower first: a single block of the lowest tier that runs the
     * recipe, else a plain multiblock, then the parallel ones, the multi smelter and steam. JEI's own order is
     * arbitrary.
     *
     * @param tier the block's tier
     */
    public static int defaultRank(final Kind kind, final int tier, final int recipeTier, final long startEu) {
        final int group = switch (kind) {
            case SINGLE -> 0;
            case PARALLEL, PARALLEL_EBF -> 2;
            case MULTI_SMELTER -> 3;
            case STEAM_LOW, STEAM_HIGH, STEAM_MULTI -> 4;
            default -> 1;
        };
        // Only a single block and a fusion reactor run at their own tier; a machine that cannot run it ranks last.
        final boolean own = kind == Kind.SINGLE || kind == Kind.FUSION;
        final boolean runs = kind == Kind.SINGLE ? tier >= recipeTier
            : kind == Kind.FUSION ? tier >= recipeTier && fusionHolds(tier, startEu)
                : !kind.steam() || recipeTier <= LV;
        return (runs ? 0 : 1000) + group * 100 + (!own ? 0 : runs ? tier : MAX_TIER - tier);
    }

    public static Run run(final Recipe r, final Setup s) {
        final Kind kind = s.kind();
        final int voltageTier = tierOf(r.voltage());
        final long eut = r.eut();
        final int duration = Math.max(1, r.duration());

        if (kind.steam()) {
            final boolean tierShort = voltageTier > LV;
            // A bronze machine burns 1 mB of steam for each EU, a steel one and the steam multiblocks 2.
            return switch (kind) {
                case STEAM_LOW -> new Run(duration * 2, 0, 1, 0, tierShort, false, eut);
                case STEAM_HIGH -> new Run(duration, 0, 1, 0, tierShort, false, 2 * eut);
                default -> {
                    // The steam grinder and oven never draw more than 32 EU/t, however many run at once.
                    final double times = eut * 0.8888 * 8 <= 32 ? 0.8888 * 8 : 32.0 / eut;
                    final long drawn = (long) (r.voltage() * times) * Math.max(1, r.amperage());
                    yield new Run(Math.max(1, (int) (duration * 1.5)), 0, 8, 0, tierShort, false, 2 * drawn);
                }
            };
        }

        final boolean single = kind == Kind.SINGLE;
        final int machineTier = single || kind == Kind.FUSION ? s.tier() : multiblockTier(s.tier(), s.amps());
        final long maxV = single || kind == Kind.FUSION ? voltage(s.tier()) : overclockVoltage(s.tier(), s.amps());

        if (kind == Kind.MULTI_SMELTER) return smelter(s, maxV, eut);

        final boolean heated = kind == Kind.EBF || kind == Kind.PARALLEL_EBF;
        final int bonus = 100 * Math.max(0, machineTier - MV);
        final int machineTemp = s.coilHeat() + bonus;
        final boolean cold = heated && r.heat() > machineTemp;
        final boolean tierShort = eut > 0 && voltageTier > machineTier
            || kind == Kind.FUSION && !fusionHolds(s.tier(), r.startEu());

        if (eut <= 0) return new Run(duration, 0, 1, 0, tierShort, cold, 0);

        long volts = r.voltage();
        final long amps = Math.max(1, r.amperage());
        int hatch = 1;
        if (kind.parallelHatch() && s.hatch() > 1) {
            hatch = (int) Math.max(1, Math.min(s.hatch(), maxV / eut));
            volts *= hatch;
        }

        // A recipe above the machine's tier does not run; show it un-overclocked.
        if (tierShort) return new Run(duration, volts * amps, hatch, 0, true, cold, 0);

        final long total = volts * amps;
        int ocs = tierOf(maxV) - tierOf(total);
        if (tierOf(total) == ULV) ocs--;

        if (heated && r.heat() >= 900) {
            final int steps = (machineTemp - r.heat()) / 900;
            if (steps >= 1) volts = (long) (volts * Math.pow(0.95, steps));
        }

        Overclock oc = Overclock.NONE;
        if (ocs != 0) {
            oc = switch (kind) {
                case SINGLE, NORMAL -> standard(total, duration, ocs, maxV, 0.5, 4);
                case FUSION -> standard(total, duration, ocs, maxV, 0.5, 2);
                case PERFECT -> subtick(total, duration, ocs, maxV, 0.25, 4, maxSubtick(total, duration, ocs, maxV));
                case EBF, PARALLEL_EBF -> coil(total, duration, ocs, maxV, r.heat(), machineTemp,
                    maxSubtick(total, duration, ocs, maxV));
                default -> subtick(total, duration, ocs, maxV, 0.5, 4, maxSubtick(total, duration, ocs, maxV));
            };
        }

        int ticks = r.cwu() ? (int) Math.max(1, duration * (1f - 0.025f * oc.level))
            : Math.max(1, (int) (duration * oc.durationMultiplier));
        volts = (long) (volts * oc.voltageMultiplier);

        if (kind == Kind.CRACKER && s.coilTier() > 0) volts = (long) (volts * Math.max(0.1, 1.0 - s.coilTier() * 0.1));
        if (kind == Kind.PYROLYSE) {
            final double m = s.coilTier() == 0 ? 4.0 / 3.0 : 2.0 / (s.coilTier() + 1);
            ticks = Math.max(1, (int) (ticks * m));
        }

        return new Run(ticks, volts * amps, hatch * oc.parallel, oc.level, false, cold, 0);
    }

    /** The multi smelter turns every smelting recipe into a batch of its own time and draw. */
    private static Run smelter(final Setup s, final long maxV, final long recipeEut) {
        final int max = 32 * Math.max(1, s.coilLevel());
        // As many at once as the hatches could run at the recipe's own draw (a furnace's 4, an alloy smelter's more).
        final long fit = recipeEut > 0 ? maxV / recipeEut : max;
        final int parallel = (int) Math.max(1, Math.min(max, fit));
        final int base = Math.max(1, (int) (128 * 2.0 * parallel / max));
        long volts = Math.max(1, (long) (4 * max / (8.0 * Math.max(1, s.coilDiscount()))));
        int ocs = tierOf(maxV) - tierOf(volts);
        if (tierOf(volts) == ULV) ocs--;
        final Overclock oc = ocs == 0 ? Overclock.NONE : standard(volts, base, ocs, maxV, 0.5, 4);
        final int ticks = Math.max(1, (int) (base * oc.durationMultiplier));
        volts = (long) (volts * oc.voltageMultiplier);
        return new Run(ticks, volts, parallel, oc.level, fit < 1, false, 0);
    }

    /** A chanced item's chance after overclocks, out of {@code max}. */
    public static int boostedChance(final int chance, final int max, final int boost, final long recipeEut,
        final int ocs) {
        if (ocs <= 0) return chance;
        final int diff = tierOf(recipeEut) == ULV ? ocs - 1 : ocs;
        return (int) Math.max(0, Math.min(max, chance + (long) boost * diff));
    }

    private record Overclock(double voltageMultiplier, double durationMultiplier, int level, int parallel) {

        static final Overclock NONE = new Overclock(1, 1, 0, 1);
    }

    private static int maxSubtick(final long eut, final int duration, final int ocs, final long maxV) {
        final int lg = (31 - Integer.numberOfLeadingZeros(Math.max(1, duration))) / 2;
        if (lg > ocs) return 16;
        final int shift = Math.max(0, Math.min(30, 2 * (ocs - lg)));
        final long wanted = Math.min(Integer.MAX_VALUE, (1L << shift) + 1);
        return (int) Math.max(1, Math.min(wanted, maxV / eut));
    }

    private static Overclock standard(double eut, final int recipeDuration, int ocs, final long maxV,
        final double durationFactor, final double voltageFactor) {
        double duration = recipeDuration;
        int level = 0;
        while (ocs-- > 0) {
            final double next = eut * voltageFactor;
            if (next > maxV || duration * durationFactor < 1) break;
            duration *= durationFactor;
            eut = next;
            level++;
        }
        return new Overclock(Math.pow(voltageFactor, level), Math.pow(durationFactor, level), level, 1);
    }

    private static Overclock subtick(double eut, final int recipeDuration, int ocs, final long maxV,
        final double durationFactor, final double voltageFactor, final int maxParallel) {
        double duration = recipeDuration, parallel = 1, durationMultiplier = 1;
        boolean parallels = false;
        int level = 0;
        while (ocs-- > 0) {
            final double next = eut * voltageFactor;
            if (next > maxV) break;
            if (parallels || duration * durationFactor < 1) {
                final double wider = parallel / durationFactor;
                if (wider > maxParallel) break;
                parallel = wider;
                parallels = true;
            } else {
                duration *= durationFactor;
                durationMultiplier *= durationFactor;
            }
            eut = next;
            level++;
        }
        return new Overclock(Math.pow(voltageFactor, level), durationMultiplier, level, (int) parallel);
    }

    private static Overclock coil(double eut, final int recipeDuration, int ocs, final long maxV,
        final int recipeTemp, final int machineTemp, final int maxParallel) {
        int perfectLeft = Math.max(0, (machineTemp - recipeTemp) / 900) / 2;
        double duration = recipeDuration, parallel = 1, durationMultiplier = 1;
        boolean parallels = false;
        int level = 0;
        while (ocs-- > 0) {
            final boolean perfect = perfectLeft-- > 0;
            final double next = eut * 4;
            if (next > maxV) break;
            final double factor = perfect ? 0.25 : 0.5;
            if (parallels || duration * factor < 1) {
                final double wider = parallel / factor;
                if (wider > maxParallel) break;
                parallel = wider;
                parallels = true;
            } else {
                duration *= factor;
                durationMultiplier *= factor;
            }
            eut = next;
            level++;
        }
        return new Overclock(Math.pow(4, level), durationMultiplier, level, (int) parallel);
    }
}
