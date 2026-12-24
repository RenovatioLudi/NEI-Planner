package com.gtnhplanner.machines.game;

import com.gtnhplanner.compat.mc.ItemStack;
import com.gtnhplanner.data.properties.RecipeProperty;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.machines.CropsNh;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;

/** CropsNH's crop cards; the mod is not on these versions. */
public final class CropCards {

    private CropCards() {}

    public static final RecipeProperty<String> CROP_ID = RecipeProperty.<String>builder("gtnhplanner.crop.id", "")
        .build();
    public static final String FARM_UNITS = "FARM UNITS";

    public static boolean isCrop(final Node node) {
        return false;
    }

    public static boolean isCrop(final Map<RecipeProperty<?>, Object> props) {
        return false;
    }

    public static boolean isFarm(final ItemStack machine) {
        return false;
    }

    public static double builds(final Node node, final double count) {
        return com.gtnhplanner.power.FluidTank.is(node) ? 1 : count;
    }

    public static int cropsPerHarvester(final Node node) {
        return 0;
    }

    public static double drawEut(final Node node, final double crops) {
        return 0;
    }

    public static String group(final String key) {
        return "";
    }

    public static List<ItemStack> harvesterChoices(final Node node) {
        return List.of();
    }

    public static String harvesterName(final CropsNh.Setup setup) {
        return "";
    }

    public static int harvesters(final Node node, final double crops) {
        return 0;
    }

    @Nullable
    public static ItemStack harvesterStack(final CropsNh.Setup setup) {
        return null;
    }

    public static boolean pinnedByDefault(final String key) {
        return false;
    }

    @Nullable
    public static CropsNh.Setup setup(final Node node) {
        return null;
    }

    @Nullable
    public static String slots(final Node node) {
        return null;
    }

    public static String tierName(final Node node) {
        return "";
    }

    public static Map<String, String> change(final Node node, final String key, final String value) {
        return Map.of(key, value);
    }

    @Nullable
    public static Map.Entry<String, String> stepTier(final Node node, final int step) {
        return null;
    }
}
