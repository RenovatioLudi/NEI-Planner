package com.gtnhplanner.compat.gl;

//#if >=26.1.2
import java.lang.reflect.Field;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix3x2f;
import com.mojang.blaze3d.vertex.VertexConsumer;
//#endif
//#if >=26.4
import net.minecraft.client.gui.GuiPipeline;
//#elif >=26.3
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
//#elif >=26.1.2
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
//#endif

//#if >=26.1.2
/**
 * Flat coloured triangles for the extracted GUI, which has no call for them: one element of the GUI's quads, each
 * triangle a quad with its last corner twice.
 */
record Triangles(Matrix3x2f pose, float[] xy, int[] argb, int count, ScreenRectangle scissorArea,
    ScreenRectangle bounds) implements GuiElementRenderState {

    private static Field state;

    /** {@code clip} is the current scissor in screen coordinates {x0, y0, x1, y1}, or null. */
    static void submit(final GuiGraphicsExtractor g, final float[] xy, final int[] argb, final int count,
        final int[] clip) {
        final Matrix3x2f pose = new Matrix3x2f(g.pose());
        float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
        final org.joml.Vector2f p = new org.joml.Vector2f();
        for (int i = 0; i < count; i++) {
            pose.transformPosition(xy[i * 2], xy[i * 2 + 1], p);
            x0 = Math.min(x0, p.x);
            y0 = Math.min(y0, p.y);
            x1 = Math.max(x1, p.x);
            y1 = Math.max(y1, p.y);
        }
        final ScreenRectangle scissor = clip == null ? null
            : new ScreenRectangle(clip[0], clip[1], Math.max(0, clip[2] - clip[0]), Math.max(0, clip[3] - clip[1]));
        ScreenRectangle box = new ScreenRectangle(
            (int) Math.floor(x0),
            (int) Math.floor(y0),
            (int) Math.ceil(x1 - x0) + 1,
            (int) Math.ceil(y1 - y0) + 1);
        if (scissor != null) box = scissor.intersection(box);
        if (box == null) return;
        renderState(g).addGuiElement(
            new Triangles(
                pose,
                java.util.Arrays.copyOf(xy, count * 2),
                java.util.Arrays.copyOf(argb, count),
                count,
                scissor,
                box));
    }

    /** The extractor's own list of elements, private in the game; found by its type so no access rule is needed. */
    private static GuiRenderState renderState(final GuiGraphicsExtractor g) {
        try {
            if (state == null) {
                for (final Field f : GuiGraphicsExtractor.class.getDeclaredFields()) {
                    if (f.getType() == GuiRenderState.class) {
                        f.setAccessible(true);
                        state = f;
                    }
                }
            }
            return (GuiRenderState) state.get(g);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void buildVertices(final VertexConsumer out) {
        for (int i = 0; i + 2 < count; i += 3) {
            vertex(out, i);
            vertex(out, i + 1);
            vertex(out, i + 2);
            vertex(out, i + 2);
        }
    }

    private void vertex(final VertexConsumer out, final int i) {
        out.addVertexWith2DPose(pose, xy[i * 2], xy[i * 2 + 1])
            .setColor(argb[i]);
    }

    //#endif
    //#if >=26.4
    @Override
    public GuiPipeline pipeline() {
        return GuiPipeline.DEFAULT;
    }
    //#elif >=26.1.2
    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI;
    }
    //#endif
    //#if >=26.1.2

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.noTexture();
    }
}
//#endif
