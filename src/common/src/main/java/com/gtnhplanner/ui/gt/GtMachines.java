package com.gtnhplanner.ui.gt;

import com.gtnhplanner.compat.gtceu.GtceuGame;
import com.gtnhplanner.compat.mc.ItemStack;

/** GregTech CEu's machines as blocks; none without it. */
public final class GtMachines {

    private GtMachines() {}

    public record Kind(boolean multiblock, int tier, boolean steam) {}

    public static Kind of(final ItemStack stack) {
        if (stack == null || !GtceuGame.loaded()) return null;
        final GtceuGame.MachineInfo info = GtceuGame.machine(stack.vanilla());
        if (info == null) return null;
        final boolean multiblock = info.kind()
            .multiblock();
        return new Kind(multiblock, multiblock ? -1 : info.tier(), info.kind()
            .steam());
    }
}
