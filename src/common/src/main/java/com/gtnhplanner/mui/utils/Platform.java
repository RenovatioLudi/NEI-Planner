package com.gtnhplanner.mui.utils;

import java.util.function.Consumer;

import com.gtnhplanner.compat.gl.Gfx;

/** ModularUI's drawing entry for the planner's batches: coloured triangles. */
public final class Platform {

    private Platform() {}

    public enum DrawMode {
        TRIANGLES
    }

    public enum VertexFormat {
        POS_COLOR
    }

    public static void setupDrawColor() {
        Gfx.color(1, 1, 1, 1);
    }

    public static void startDrawing(final DrawMode mode, final VertexFormat format,
        final Consumer<Buffer> consumer) {
        final Buffer buffer = new Buffer();
        consumer.accept(buffer);
        Gfx.triangles(buffer.xy, buffer.argb, buffer.count);
    }

    /** A vertex at a time: {@code pos(..).color(..).endVertex()}. */
    public static final class Buffer {

        private float[] xy = new float[96];
        private int[] argb = new int[48];
        private int count;

        public Buffer pos(final double x, final double y, final double z) {
            if (count == argb.length) {
                argb = java.util.Arrays.copyOf(argb, count * 2);
                xy = java.util.Arrays.copyOf(xy, count * 4);
            }
            xy[2 * count] = (float) x;
            xy[2 * count + 1] = (float) y;
            return this;
        }

        public Buffer color(final int r, final int g, final int b, final int a) {
            argb[count] = a << 24 | r << 16 | g << 8 | b;
            return this;
        }

        public void endVertex() {
            count++;
        }
    }
}
