package com.gtnhplanner.compat.fml;

public class TickEvent {

    public enum Phase {
        START, END
    }

    public final Phase phase;

    protected TickEvent(final Phase phase) {
        this.phase = phase;
    }

    public static final class ClientTickEvent extends TickEvent {

        public ClientTickEvent(final Phase phase) {
            super(phase);
        }
    }

    public static final class RenderTickEvent extends TickEvent {

        public RenderTickEvent(final Phase phase) {
            super(phase);
        }
    }
}
