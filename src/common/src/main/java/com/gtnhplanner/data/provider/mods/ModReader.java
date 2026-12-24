package com.gtnhplanner.data.provider.mods;

import java.util.Map;

import com.gtnhplanner.api.RecipePropertyAPI;
import com.gtnhplanner.compat.jei.ModRecipeHandler;
import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.data.MachineProfile;
import com.gtnhplanner.data.RecipeContext;
import com.gtnhplanner.data.Settings;
import com.gtnhplanner.data.effect.EffectResult;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.flowchart.Port;
import com.gtnhplanner.power.Energy;

/**
 * Reads another mod's recipe pages. To add a mod, subclass this in this package and add one line to
 * {@link ModReaders}:
 * <ul>
 * <li>{@link #takes} names the category uids it reads.</li>
 * <li>{@link #register} registers one profile per kind of machine, each started with {@link #profile}; add the
 * machine's own settings (upgrades, tiers) to the builder.</li>
 * <li>{@link #read} runs on every refresh. The card already holds what JEI's input and output slots show (catalyst
 * slots are left off). Drop inputs that are shown but not used up, set output chances, add what a craft takes in mana
 * or the like with {@link #energy}, and return the recipe's numbers.</li>
 * <li>{@link #effect} is overridden when settings change the time, the draw or the parallels.</li>
 * </ul>
 * The mod is not on the compile path: read its recipes with {@link Reflect}. Do not name its classes in code.
 * <p>
 * A mod's own JEI ingredient (a Mekanism chemical) is on the card as a port of type {@code RecipePropertyAPI.FLUID},
 * its amount in mB, whose {@code FluidStack.getFluid().isIngredient()} is true and whose {@code getName()} is
 * {@code jei:<ingredient class>/<JEI's unique id>} (the id ends in the registry name for Mekanism). Adjust it as any
 * port: {@code node.inputs.removeIf(...)} drops it, {@code setChance} sets a chance, and for another amount set the
 * stack's {@code amount} ({@code setExactAmount} for a fraction of a mB).
 */
public abstract class ModReader {

    /**
     * A recipe's numbers.
     *
     * @param profile the id of a profile this reader registered
     * @param ticks   ticks a craft takes, 0 when the recipe does not say (the card then asks)
     * @param energy  drawn a tick while it runs, in {@code unit}
     * @param made    energy a tick a generator puts out, 0 for none; the card gets an output port for it once the time
     *                is known
     * @param unit    of {@code energy} and {@code made}; the profile's
     */
    public record Numbers(String profile, int ticks, double energy, double made, Energy.Unit unit) {}

    public abstract boolean takes(String uid);

    public abstract void register();

    public abstract Numbers read(Node node, ModRecipeHandler<?> page, int number);

    /** Whether a catalyst JEI lists for a category is a machine; one that is not is left out of the card's choices. */
    public boolean runs(final String uid, final ItemStack catalyst) {
        return true;
    }

    /** Where one of them goes in the card's machine menu; lowest first, and the first is what a new card gets. */
    public int rank(final String uid, final ItemStack catalyst) {
        return 0;
    }

    /** The craft's exact ticks and draw a tick on a card with these settings, before the tick rate setting. */
    public EffectResult effect(final Numbers numbers, final Map<String, Object> settings) {
        final int ticks = ticks(numbers, settings);
        if (ticks <= 0) return new EffectResult(0, Math.round(numbers.energy()), 1);
        return new EffectResult(0, 0, 1).exact(ticks, numbers.energy());
    }

    /** The recipe's time, else the one typed on the card; 0 for neither. */
    public static int ticks(final Numbers numbers, final Map<String, Object> settings) {
        return numbers.ticks() > 0 ? numbers.ticks()
            : MachineProfile.getInt(settings, Settings.DURATION_TICKS.key(), 0);
    }

    /** A profile with the machine count, the tick rate and, for a recipe without a time, the duration. */
    protected static MachineProfile.Builder profile(final String id, final String name, final Energy.Unit unit) {
        return MachineProfile.builder(id, name)
            .energyUnit(unit)
            .setting(Settings.MACHINES.def())
            .setting(Settings.TICK_MODIFIER.def())
            .setting(
                Settings.DURATION_TICKS.def()
                    .withVisibility((ctx, s) -> untimed(ctx)));
    }

    /** A port of an amount a craft takes or gives: add it to the node's inputs or outputs. */
    protected static Port<Energy> energy(final double perCraft, final Energy.Unit unit) {
        final Port<Energy> port = new Port<>(RecipePropertyAPI.POWER, new Energy(perCraft, unit), 1f);
        port.setExactAmount(perCraft);
        return port;
    }

    private static boolean untimed(final RecipeContext ctx) {
        final ModProvider.Read read = ctx.getOrDefault(ModProvider.READ, null);
        return read != null && read.numbers()
            .ticks() <= 0;
    }
}
