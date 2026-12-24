package com.gtnhplanner.ui.quest;

import com.gtnhplanner.compat.mc.ItemStack;
import java.util.function.Consumer;
import javax.annotation.Nullable;

/** BetterQuesting's quest book; the mod is not on these versions. */
public final class QuestBook {

    private QuestBook() {}

    public record Look(String name, @Nullable ItemStack icon, @Nullable String line, boolean done) {}

    @Nullable
    public static Look look(final String id) {
        return null;
    }

    public static boolean pick(final Consumer<String> picked, final Runnable back) {
        return false;
    }

    public static boolean open(final String id, final Runnable back) {
        return false;
    }
}
