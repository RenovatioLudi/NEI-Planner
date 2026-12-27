package com.gtnhplanner.data.provider.mods;

import java.util.HashMap;
import java.util.Map;

import com.gtnhplanner.api.RecipePropertyAPI;
import com.gtnhplanner.compat.jei.ModRecipeHandler;
import com.gtnhplanner.compat.nei.IRecipeHandler;
import com.gtnhplanner.data.MachineConfig;
import com.gtnhplanner.data.MachineProfile;
import com.gtnhplanner.data.SettingDef;
import com.gtnhplanner.data.Settings;
import com.gtnhplanner.data.effect.EffectResult;
import com.gtnhplanner.data.flowchart.Node;
import com.gtnhplanner.data.properties.PropertyProvider;
import com.gtnhplanner.data.properties.RecipeProperty;

/** Puts the {@link ModReaders} on the planner's cards. */
public final class ModProvider implements PropertyProvider {

    public static final ModProvider INSTANCE = new ModProvider();

    /** What a reader read for a card; only its cards have it. */
    public record Read(ModReader reader, ModReader.Numbers numbers) {}

    public static final RecipeProperty<Read> READ = RecipeProperty.<Read>builder("mod_read", null)
        .build();

    private static boolean hooked;

    private ModProvider() {}

    @Override
    public void register() {
        RecipePropertyAPI.registerExtractor(ModRecipeHandler.class, this);
        for (final ModReader reader : ModReaders.ALL) reader.register();
        if (hooked) return;
        hooked = true;
        final var before = MachineConfig.nodeEffect;
        MachineConfig.nodeEffect = (node, cfg) -> {
            if (!(node.properties.get(READ) instanceof final Read read) || !read.numbers()
                .profile()
                .equals(cfg.profileId)) return before.apply(node, cfg);
            final EffectResult result = read.reader()
                .effect(read.numbers(), cfg.settings);
            // The tick rate setting speeds the whole machine up, as it does on every card.
            final int tickRate = MachineProfile.getInt(cfg.settings, Settings.TICK_MODIFIER.key(), 100);
            if (tickRate > 0 && tickRate != 100 && result.duration() > 0)
                result.exact(result.duration() * 100.0 / tickRate, result.energy() * tickRate / 100.0);
            return result;
        };
    }

    @Override
    public Map<RecipeProperty<?>, Object> extract(final Node node, final IRecipeHandler handler,
        final int recipeIndex) {
        final Map<RecipeProperty<?>, Object> props = new HashMap<>(
            PropertyProvider.super.extract(node, handler, recipeIndex));
        if (!(handler instanceof final ModRecipeHandler<?> page)) return props;
        final ModReader reader = ModReaders.of(page.uid());
        if (reader == null) return props;
        final ModReader.Numbers numbers = reader.read(node, page, recipeIndex);
        final MachineConfig cfg = node.machineConfig;
        cfg.profileId = numbers.profile();
        for (final SettingDef<?> def : cfg.getProfile()
            .settings()) {
            cfg.settings.putIfAbsent(def.key, def.defaultValue);
            final Object value = cfg.settings.get(def.key);
            if (def.type == Integer.class && value instanceof final Number n) {
                final int clamped = Math.max(def.minInt, Math.min(def.maxInt, n.intValue()));
                if (clamped != n.intValue()) cfg.settings.put(def.key, clamped);
            }
        }
        final int ticks = ModReader.ticks(numbers, cfg.settings);
        if (numbers.made() > 0 && ticks > 0)
            node.outputs.add(ModReader.energy(numbers.made() * ticks, numbers.unit()));
        props.put(READ, new Read(reader, numbers));
        if (numbers.ticks() > 0) props.put(RecipePropertyAPI.DURATION_TICKS, numbers.ticks());
        return props;
    }
}
