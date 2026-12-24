package com.gtnhplanner.compat.mc;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;

/** The client's world, as far as the planner asks: its dimension. */
public final class World {

    public final Provider provider;

    World(final ClientLevel level) {
        provider = new Provider(level);
    }

    /** The top of the world, where a beam ends: 256 as in 1.7.10, or higher where the world is. */
    public static int ceiling() {
        final net.minecraft.world.level.Level level = net.minecraft.client.Minecraft.getInstance().level;
        //#if <=1.21.1
        return Math.max(256, level.getMaxBuildHeight());
        //#else
        return Math.max(256, level.getMaxY() + 1);
        //#endif
    }

    public static final class Provider {

        private final ClientLevel level;
        /** The dimension as 1.7.10 numbered it: 0, -1 and 1, and any other by its name. */
        public final int dimensionId;

        private Provider(final ClientLevel level) {
            this.level = level;
            dimensionId = dimensionId(level);
        }

        /** Saved with tasks and placed cards, so it comes from the dimension's name and stays the same after a restart. */
        public static int dimensionId(final Level level) {
            if (level.dimension() == Level.OVERWORLD) return 0;
            if (level.dimension() == Level.NETHER) return -1;
            if (level.dimension() == Level.END) return 1;
            //#if >=26.1.2
            return level.dimension()
                .identifier()
                .hashCode();
            //#else
            return level.dimension()
                .location()
                .hashCode();
            //#endif
        }

        public String getDimensionName() {
            //#if >=26.1.2
            return level.dimension()
                .identifier()
                .getPath();
            //#else
            return level.dimension()
                .location()
                .getPath();
            //#endif
        }
    }
}
