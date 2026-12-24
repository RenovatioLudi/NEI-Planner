package com.gtnhplanner.machines.ntm;

/**
 * HBM's Nuclear Tech Mod machines: how long one JEI page takes on a machine and what it draws, with its upgrades. The
 * rules are the machines' own, read from NTM Continuum (1.20.1 to 26.1.2) and NTM NEXT (26.2, 26.3); where the two
 * differ, {@code next} picks. Nothing here touches Minecraft, so tools/unit.sh can run it.
 */
public final class NtmMachines {

    private NtmMachines() {}

    /** Machines that share one rule, with the most levels of each upgrade their slots take. */
    public enum Family {

        /** Assembly machine, chemical plant, PUREX and precision assembler. */
        MODULE(3, 3, 3, 0),
        /** The assembly and chemical factories: four lanes at twice the speed and draw. */
        FACTORY(3, 3, 3, 0),
        /** The recipe's own time and draw, no upgrades. */
        PLAIN(0, 0, 0, 0),
        MIXER(3, 3, 6, 0),
        /** Soldering station and arc welder. */
        WELDER(3, 3, 3, 0),
        CENTRIFUGE(3, 3, 3, 0),
        CRYSTALLIZER(3, 0, 3, 3),
        ELECTROLYSER(3, 3, 3, 0),
        EXPOSURE(3, 3, 3, 0),
        CYCLOTRON(3, 3, 0, 0),
        GAS_CENTRIFUGE(0, 0, 0, 0),
        ELECTRIC_PRESS(3, 0, 0, 0),
        ELECTRIC_FURNACE(3, 3, 0, 0),
        ARC_FURNACE(3, 0, 0, 0),
        ORE_SLOPPER(3, 0, 0, 3),
        /** Liquefactor and solidifier. */
        PHASE(3, 3, 0, 0),
        PYRO(3, 3, 3, 0),
        COMPRESSOR(3, 3, 9, 0),
        /** The fusion torus, whose recipe fluids are per tick. */
        FUSION(0, 0, 0, 0),
        SHREDDER(0, 0, 0, 0),
        /** The blast di-furnace: 400 ticks of fuel heat. */
        DI_FURNACE(0, 0, 0, 0),
        REFINERY(0, 0, 0, 0),
        VACUUM(0, 0, 0, 0),
        REFORMER(0, 0, 0, 0),
        HYDROTREATER(0, 0, 0, 0),
        CRACKER(0, 0, 0, 0),
        FRACTION(0, 0, 0, 0),
        /** Heat, flux, laser and hand-driven machines: the time is set on the card. */
        MANUAL(0, 0, 0, 0);

        public final int speed, power, overdrive, effect;

        Family(final int speed, final int power, final int overdrive, final int effect) {
            this.speed = speed;
            this.power = power;
            this.overdrive = overdrive;
            this.effect = effect;
        }
    }

    /**
     * What the recipe says, as far as a machine reads it.
     *
     * @param duration     the recipe's ticks, 0 when it has none
     * @param power        the recipe's HE/t, 0 when it has none
     * @param inputMb      mB of the first fluid input on the page, 0 when it has none
     * @param productivity a crystallizer recipe's chance per effect level to keep its input
     * @param operations   the operations a gas centrifuge cascade takes, 1 for a single recipe
     * @param batch        the most of one stack an arc furnace's slot holds of this recipe
     */
    public record Recipe(int duration, long power, int inputMb, float productivity, long operations, int batch) {

        public static final Recipe NONE = new Recipe(0, 0, 0, 0f, 1, 64);
    }

    /** The upgrade levels in a machine; gas centrifuges take only their own high-speed upgrade. */
    public record Upgrades(int speed, int power, int overdrive, int effect, boolean gcSpeed) {

        public static final Upgrades NONE = new Upgrades(0, 0, 0, 0, false);
    }

    /**
     * One craft on one machine.
     *
     * @param ticks       ticks a craft takes, on average where a machine finishes several a tick
     * @param hePerTick   HE/t one machine draws while it runs
     * @param parallel    crafts one machine runs at once
     * @param itemInput   what each item input is multiplied by (a crystallizer keeping its input)
     */
    public record Run(double ticks, double hePerTick, int parallel, double itemInput) {}

    /** The machine a page runs on, by the recipe category's path and the chosen machine block's. */
    public static Family family(final String category, final String machine) {
        // NTM Continuum names some machines' blocks for their idle state ("machine_electric_furnace_off").
        final String m = machine == null ? ""
            : machine.endsWith("_off") ? machine.substring(0, machine.length() - 4) : machine;
        switch (m) {
            case "machine_assembly_machine", "machine_chemical_plant", "machine_purex", "machine_precass":
                return Family.MODULE;
            case "machine_assembly_factory", "machine_chemical_factory":
                return Family.FACTORY;
            case "machine_mixer":
                return Family.MIXER;
            case "machine_soldering_station", "machine_arc_welder":
                return Family.WELDER;
            case "machine_centrifuge":
                return Family.CENTRIFUGE;
            case "machine_crystallizer":
                return Family.CRYSTALLIZER;
            case "machine_electrolyser":
                return Family.ELECTROLYSER;
            case "machine_exposure_chamber":
                return Family.EXPOSURE;
            case "machine_cyclotron":
                return Family.CYCLOTRON;
            case "machine_gascent":
                return Family.GAS_CENTRIFUGE;
            case "machine_epress":
                return Family.ELECTRIC_PRESS;
            case "machine_electric_furnace":
                return Family.ELECTRIC_FURNACE;
            case "machine_arc_furnace":
                return Family.ARC_FURNACE;
            case "machine_ore_slopper":
                return Family.ORE_SLOPPER;
            case "machine_liquefactor", "machine_solidifier":
                return Family.PHASE;
            case "machine_pyrooven":
                return Family.PYRO;
            case "machine_compressor", "machine_compressor_compact":
                return Family.COMPRESSOR;
            case "fusion_torus":
                return Family.FUSION;
            case "machine_shredder":
                return Family.SHREDDER;
            case "machine_refinery":
                return Family.REFINERY;
            case "machine_vacuum_distill":
                return Family.VACUUM;
            case "machine_catalytic_reformer":
                return Family.REFORMER;
            case "machine_hydrotreater":
                return Family.HYDROTREATER;
            case "machine_catalytic_cracker", "machine_cracking_tower":
                return Family.CRACKER;
            case "machine_fraction_tower":
                return Family.FRACTION;
            case "machine_difurnace", "machine_difurnace_rtg":
                return Family.DI_FURNACE;
            case "machine_press", "furnace_combination", "machine_furnace_combination", "machine_coker", "machine_crucible", "machine_sawmill",
                "machine_silex", "machine_ammo_press", "rbmk_outgasser", "machine_reactor_breeding":
                return Family.MANUAL;
            default:
                break;
        }
        // A machine not listed (a new one, or a page with no machine to pick): by the page.
        return switch (category) {
            case "combination", "combination_oven", "coker", "crucible_alloy", "crucible_alloying", "sawmill", "silex",
                "ammo_press", "outgasser", "fluid_breeder", "breeder", "radiolysis", "boiling", "cooling", "deuterium" -> Family.MANUAL;
            default -> Family.PLAIN;
        };
    }

    /**
     * One craft of {@code recipe} on a machine of {@code family} with {@code up}; a manual machine, or a recipe that
     * gives no time where the machine needs it, takes {@code setTicks} (the card's own setting, or a second).
     */
    public static Run run(final Family family, final Recipe recipe, final Upgrades up, final boolean next,
        final int setTicks) {
        final int s = clamp(up.speed(), family.speed), p = clamp(up.power(), family.power),
            o = clamp(up.overdrive(), family.overdrive), e = clamp(up.effect(), family.effect);
        // A recipe with no time of its own takes the card's, one second until the player sets it.
        final int d = recipe.duration() > 0 ? recipe.duration() : setTicks > 0 ? setTicks : 20;
        final long power = recipe.power();
        return switch (family) {
            case MODULE, FACTORY -> {
                final int lanes = family == Family.FACTORY ? 4 : 1;
                final double twice = family == Family.FACTORY ? 2 : 1;
                final double speed = (1 + s / 3D + o) * twice;
                final double draw = (1 - p * 0.25 + s + o * 10 / 3D) * twice;
                yield new Run(Math.max(1, d / speed), lanes * (double) (long) (power * draw), lanes, 1);
            }
            case MIXER -> {
                int c;
                if (next) {
                    c = 50 + 150 * s;
                    c = (int) (c - c * p * 0.25D);
                } else {
                    c = 50 + s * 150;
                    c -= (int) (c * p * 0.25D);
                }
                c *= o * 3 + 1;
                int t = d;
                t -= t * s / 4;
                t /= o + 1;
                yield one(Math.max(1, t), c);
            }
            case WELDER -> {
                final int t = d - d * s / 6 + d * p / 3;
                long c = power + power * s - power * p / 6;
                c *= 1L << o;
                yield one(Math.max(1, Math.ceil(t / (1D + o))), c);
            }
            case CENTRIFUGE -> {
                int c = 200;
                int speed = 1 + s;
                c += s * 200;
                speed *= 1 + o * 5;
                c += o * 200 * 50;
                c /= 1 + p;
                yield one(Math.ceil(200D / speed), c);
            }
            case CRYSTALLIZER -> {
                final int dur = s > 0 ? (int) Math.ceil(d * Math.max(1F - 0.25F * s, 0.25F)) : d;
                final int cycles = Math.min(1 + 2 * o, 7);
                final double keep = Math.min(e * (double) recipe.productivity(), 0.99);
                // Done once progress passes the duration, a step after it.
                yield new Run((dur + 1D) / cycles, (1000L + s * 1000L + e * 2000L) * cycles, 1, 1 - keep);
            }
            case ELECTROLYSER -> {
                final int faster = s - Math.min(p, 1);
                final int dur = (int) Math.ceil(d * Math.max(1F - 0.25F * faster, 0.2F));
                final int usage = 10_000 - 10_000 * p / 4 + 10_000 * s;
                final int cycles = Math.min(1 + o * 2, 7);
                yield one((double) dur / cycles, (long) usage * cycles);
            }
            case EXPOSURE -> {
                int c = 10_000;
                int t = 200 - 200 / 4 * s;
                c *= s / 2 + 1;
                t *= p / 2 + 1;
                c /= p + 1;
                t /= o + 1;
                c *= o * 2 + 1;
                // A page is one particle capsule: eight operations.
                yield one(8 * Math.max(1, t), c);
            }
            // Three particle-and-target pairs run at once.
            case CYCLOTRON -> new Run(Math.ceil(690D / (s + 1)), 1_000_000 - 100_000 * p, 3, 1);
            case GAS_CENTRIFUGE -> {
                final long ops = Math.max(1, recipe.operations());
                if (next) {
                    final long ticks = Math.max(ops, d - (up.gcSpeed() ? 70 * ops : 0));
                    yield one(ticks, power + (up.gcSpeed() ? 100 : 0));
                }
                yield one(ops * (up.gcSpeed() ? 80D : 150D), up.gcSpeed() ? 300 : 200);
            }
            case ELECTRIC_PRESS -> {
                final int speed = 1 + s;
                final int down = (int) (45 * (1.0D + speed / 4.0D));
                final int up2 = (int) (20 * (1.0D + speed / 4.0D));
                final int delay = 5 - speed + 1;
                yield one(ceil(200, down) + delay + ceil(200, up2) + delay, 100);
            }
            case ELECTRIC_FURNACE -> one(100 - s * 25 + p * 10, 50 + s * 50 - p * 15);
            case ARC_FURNACE -> {
                final int melt = 400 / (s * 2 + 1);
                final int delay = (int) (120F / (s * 0.5F + 1F));
                final double lid = Math.ceil(60D / (s * 0.5D + 1));
                final double cycle = melt + delay + lid;
                // It draws only while melting: the card shows the average over its whole cycle.
                final double draw = (int) (1_000 * Math.pow(5, s)) * melt / cycle;
                final int perSlot = Math.max(1, Math.min(s == 0 ? 1 : 2 << s, recipe.batch()));
                yield new Run(cycle, draw, 20 * perSlot, 1);
            }
            case ORE_SLOPPER -> one(600 - s * 150, 200 + 200 * s / 2 + 200 * e);
            case PHASE -> one(60 - 60 / 4 * s, (250 + 250 * s) / (p + 1));
            case PYRO -> one(
                Math.max((d - s * (d / 4)) / (o * 2 + 1), 1),
                (int) (10_000 * Math.pow(s + 2 * o + 1, 2)) / (p + 1));
            case COMPRESSOR -> {
                int t = recipe.duration() > 0 ? recipe.duration() / (s + 1) : new int[] { 100, 60, 20, 10 }[s];
                t /= o + 1;
                yield one(Math.max(1, t), 2500 / (p + 1) * (2 * o + 1));
            }
            case FUSION, PLAIN, MANUAL -> one(d, power);
            case SHREDDER -> one(60, 5);
            case DI_FURNACE -> one(400, 0);
            // The oil machines work a fixed amount at a time; NEXT's pages show one operation, Continuum's ten.
            case REFINERY -> one(operations(recipe, false), 5);
            case VACUUM -> one(operations(recipe, next), next && power > 0 ? power : 10_000);
            case REFORMER -> one(operations(recipe, next), next ? power : 20_000);
            case HYDROTREATER -> one(2 * operations(recipe, next), next ? power / 2D : 10_000);
            case CRACKER -> one(2.5 * operations(recipe, next), 0);
            case FRACTION -> one(10 * operations(recipe, next), 0);
        };
    }

    private static double operations(final Recipe recipe, final boolean onePerPage) {
        return onePerPage ? 1 : Math.max(1, recipe.inputMb() / 100D);
    }

    private static Run one(final double ticks, final double hePerTick) {
        return new Run(ticks, hePerTick, 1, 1);
    }

    private static double ceil(final int total, final int step) {
        return (total + step - 1) / step;
    }

    private static int clamp(final int level, final int max) {
        return Math.max(0, Math.min(level, max));
    }
}
