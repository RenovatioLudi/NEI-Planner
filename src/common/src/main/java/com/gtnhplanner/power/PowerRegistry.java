package com.gtnhplanner.power;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.gtnhplanner.compat.Platform;
import com.gtnhplanner.data.provider.NtmProvider;
import com.gtnhplanner.power.sources.Botania;
import com.gtnhplanner.power.sources.Endgame;
import com.gtnhplanner.power.sources.Engines;
import com.gtnhplanner.power.sources.Ntm;
import com.gtnhplanner.power.sources.Railcraft;
import com.gtnhplanner.power.sources.Reactors;
import com.gtnhplanner.power.sources.Singleblocks;
import com.gtnhplanner.power.sources.Sofc;
import com.gtnhplanner.power.sources.SteamMakers;
import com.gtnhplanner.power.sources.Turbines;

/**
 * Every power source a plan may name. The website's GTNH generators, in its order (registry.ts), stay resolvable so a
 * plan that holds one still reads; the picker lists only the generators of this game, which are NTM's and Botania's
 * flowers. Source ids are stored in plans; never rename a shipped id.
 */
public final class PowerRegistry {

    private static List<PowerSource> sources;
    private static List<PowerSource> ntm;
    private static List<PowerSource> botania;
    private static Map<String, PowerSource> byId;

    /** The generators the picker offers: NTM's and Botania's, for the mods installed. */
    public static synchronized List<PowerSource> sources() {
        final boolean hbm = Platform.isModLoaded("hbm"), flowers = Platform.isModLoaded("botania");
        if (!hbm && !flowers) return List.of();
        build();
        final List<PowerSource> out = new ArrayList<>();
        if (hbm) out.addAll(ntm);
        if (flowers) out.addAll(botania);
        return out;
    }

    private static synchronized void build() {
        if (sources == null) {
            final List<PowerSource> all = new ArrayList<>();
            all.addAll(Singleblocks.sources());
            all.addAll(Engines.sources());
            all.addAll(Sofc.sources());
            all.addAll(SteamMakers.sources());
            all.addAll(Turbines.sources());
            all.addAll(Reactors.reactorSources());
            all.addAll(Reactors.passiveSources());
            all.addAll(Endgame.sources());
            // The Other column's one source, after its planning cards.
            all.addAll(Railcraft.otherSources());
            final Map<String, PowerSource> index = new LinkedHashMap<>();
            for (final PowerSource source : all) index.put(source.id(), source);
            ntm = Ntm.sources(NtmProvider.next());
            for (final PowerSource source : ntm) index.put(source.id(), source);
            botania = Botania.sources();
            for (final PowerSource source : botania) index.put(source.id(), source);
            sources = Collections.unmodifiableList(all);
            byId = index;
        }
    }

    @Nullable
    public static PowerSource get(final String sourceId) {
        // The planning cards are listed apart from the generator catalog (others()).
        if (CustomRate.ID.equals(sourceId)) return CustomRate.SOURCE;
        if (FluidTank.ID.equals(sourceId)) return FluidTank.SOURCE;
        if (CropFarm.ID.equals(sourceId)) return CropFarm.SOURCE;
        build();
        return byId.get(sourceId);
    }

    /**
     * The planning cards, first in the picker's Other column: never in {@link #sources()}, the generator catalog. The
     * column's sources follow them ({@link #inGroup}).
     */
    public static List<PowerSource> others() {
        return List.of(CustomRate.SOURCE, FluidTank.SOURCE, CropFarm.SOURCE);
    }

    public static List<PowerSource> inGroup(final PowerGroup group) {
        final List<PowerSource> out = new ArrayList<>();
        if (group == PowerGroup.OTHER) out.addAll(others());
        for (final PowerSource source : sources()) {
            if (source.group() == group) out.add(source);
        }
        return out;
    }

    private PowerRegistry() {}
}
