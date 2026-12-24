package com.gtnhplanner.compat.mc;

import com.gtnhplanner.ui.gt.StructureGhosts;
import com.gtnhplanner.ui.world.WorldMarks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import org.joml.Matrix4f;
import org.joml.Vector3f;

//#if >=26.1.2
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;
//#else
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.phys.Vec3;
//#endif

//#if <=1.20.1
import com.mojang.blaze3d.vertex.PoseStack;
//#elif <=1.21.1
import com.mojang.blaze3d.vertex.BufferUploader;
import org.joml.Matrix4fStack;
//#endif

/**
 * Draws the world view's shapes. From 26.1 the flat ones are handed to the game as gizmos once a tick, which draws
 * them every frame until the next, and the ghosts are submitted as custom geometry each frame ({@code submit}). Before
 * that each loader calls {@code world} while the world is being drawn, which also gives the camera the HUD projects
 * with ({@link WorldCamera}).
 */
public final class WorldPainter implements WorldShapes {

    //#if <=1.20.1
    private static final net.minecraft.resources.ResourceLocation WHITE = new net.minecraft.resources.ResourceLocation(
        "gtnhplanner",
        "textures/white.png");
    //#elif <=1.21.1
    private static final net.minecraft.resources.ResourceLocation WHITE = net.minecraft.resources.ResourceLocation
        .fromNamespaceAndPath("gtnhplanner", "textures/white.png");
    //#else
    private static final net.minecraft.resources.Identifier WHITE = net.minecraft.resources.Identifier
        .fromNamespaceAndPath("gtnhplanner", "textures/white.png");
    //#endif

    /** A label to draw, and where ({@link WorldShapes#label}). */
    private record Label(Vec3 at, float scale, String name, String far, int nameColour, int farColour) {}

    private final java.util.List<Label> labels = new java.util.ArrayList<>();

    /** World frames drawn, which a task's screenshot waits on. */
    private static long frames;

    public static long frames() {
        return frames;
    }

    /**
     * A label's own space (x right, y down, in font pixels) to the world from the camera: square to the view.
     */
    private static Matrix4f facing(final Matrix4f view, final Label l, final double cx, final double cy,
        final double cz) {
        final float s = l.scale();
        return new Matrix4f(
            view.m00() * s,
            view.m10() * s,
            view.m20() * s,
            0,
            -view.m01() * s,
            -view.m11() * s,
            -view.m21() * s,
            0,
            view.m02() * s,
            view.m12() * s,
            view.m22() * s,
            0,
            (float) (l.at().x - cx),
            (float) (l.at().y - cy),
            (float) (l.at().z - cz),
            1);
    }

    /** A label's dark panel, from the camera: just behind its text. */
    private static java.util.List<GhostModel.Corner> panel(final Label l, final Matrix4f to, final Font font) {
        final float w = Math.max(font.width(l.name()), font.width(l.far()));
        final float x0 = -w / 2 - 3, x1 = w / 2 + 3, y0 = -2, y1 = 19;
        final java.util.List<GhostModel.Corner> corners = new java.util.ArrayList<>(4);
        for (final float[] p : new float[][] { { x0, y0 }, { x0, y1 }, { x1, y1 }, { x1, y0 } }) {
            final Vector3f at = to.transformPosition(new Vector3f(p[0], p[1], -0.01f));
            corners.add(new GhostModel.Corner(at.x, at.y, at.z, 0, 0, 0xC0101114));
        }
        return corners;
    }

    @Override
    public void label(final Vec3 at, final float scale, final String name, final String far, final int nameColour,
        final int farColour) {
        labels.add(new Label(at, scale, name, far, nameColour, farColour));
    }

    /** A ghost's alpha: a lone machine's see-through, a structure's see-through, or solid. */
    private static final float FAINT = 0.55f, FAINT_STRUCTURE = 0.5f, SOLID = 1f;

    /** Ghosts that real blocks hide (structures and solid ones), and see-through ones drawn over everything. */
    private final java.util.List<GhostModel.Placed> behind = new java.util.ArrayList<>();
    private final java.util.List<GhostModel.Corner> over = new java.util.ArrayList<>();

    private void add(final ItemStack machine, final int x, final int y, final int z, final int facing,
        final boolean solid) {
        if (solid) behind.add(new GhostModel.Placed(x, y, z, GhostModel.of(machine, 0, 0, 0, facing, SOLID)));
        else over.addAll(GhostModel.of(machine, x, y, z, facing, FAINT));
    }

    private void add(final StructureGhosts.Ghost structure, final int x, final int y, final int z, final int facing,
        final boolean solid) {
        GhostModel.structure(behind, structure.parts(), x, y, z, facing, solid ? SOLID : FAINT_STRUCTURE);
    }

    /**
     * Nearest blocks first. Where the render types draw in the order given (26.1 on), the depth they write then leaves
     * only each structure's outside to be seen.
     */
    private void nearestFirst(final double cx, final double cy, final double cz) {
        behind.sort(java.util.Comparator.comparingDouble(p -> {
            final double dx = p.x() + 0.5 - cx, dy = p.y() + 0.5 - cy, dz = p.z() + 0.5 - cz;
            return dx * dx + dy * dy + dz * dz;
        }));
    }

    //#if >=26.1.2
    /** Whether this pass submits the ghosts (each frame) or the flat shapes (each tick). */
    private final boolean ghosts;

    private WorldPainter(final boolean ghosts) {
        this.ghosts = ghosts;
    }

    /** At the end of each tick. */
    public static void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        try (var collecting = mc.collectPerTickGizmos()) {
            WorldMarks.draw(new WorldPainter(false));
        }
    }

    /** While each frame's world is gathered: the ghosts, relative to the camera. */
    public static void submit(final SubmitNodeCollector nodes, final PoseStack pose, final CameraRenderState state) {
        if (Minecraft.getInstance().level == null) return;
        frames++;
        final Vec3 camera = state.pos;
        final WorldPainter painter = new WorldPainter(true);
        WorldMarks.draw(painter);
        painter.nearestFirst(camera.x, camera.y, camera.z);
        submit(nodes, pose, camera, RenderTypes.text(TextureAtlas.LOCATION_BLOCKS), painter.behind);
        submit(nodes, pose, camera, RenderTypes.textSeeThrough(TextureAtlas.LOCATION_BLOCKS),
            java.util.List.of(new GhostModel.Placed(0, 0, 0, painter.over)));
        final Font font = Minecraft.getInstance().font;
        // Text after the panels it sits on.
        final OrderedSubmitNodeCollector above = nodes.order(1);
        for (final Label l : painter.labels) {
            final Matrix4f to = facing(state.viewRotationMatrix, l, camera.x, camera.y, camera.z);
            submit(nodes, pose, camera, RenderTypes.textSeeThrough(WHITE),
                java.util.List.of(new GhostModel.Placed(camera.x, camera.y, camera.z, panel(l, to, font))));
            pose.pushPose();
            pose.mulPose((org.joml.Matrix4fc) to);
            above.submitText(pose, -font.width(l.name()) / 2f, 0, Component.literal(l.name())
                .getVisualOrderText(), false, Font.DisplayMode.SEE_THROUGH, 0xF000F0, l.nameColour(), 0, 0);
            above.submitText(pose, -font.width(l.far()) / 2f, 10, Component.literal(l.far())
                .getVisualOrderText(), false, Font.DisplayMode.SEE_THROUGH, 0xF000F0, l.farColour(), 0, 0);
            pose.popPose();
        }
    }

    private static void submit(final SubmitNodeCollector nodes, final PoseStack pose, final Vec3 camera,
        final RenderType type, final java.util.List<GhostModel.Placed> ghosts) {
        if (ghosts.stream()
            .allMatch(
                g -> g.corners()
                    .isEmpty()))
            return;
        nodes.submitCustomGeometry(pose, type, (at, into) -> {
            for (final GhostModel.Placed g : ghosts) for (final GhostModel.Corner c : g.corners()) into
                .addVertex(at, (float) (g.x() + c.x() - camera.x), (float) (g.y() + c.y() - camera.y),
                    (float) (g.z() + c.z() - camera.z))
                .setColor(c.argb())
                .setUv(c.u(), c.v())
                .setLight(0xF000F0);
        });
    }

    @Override
    public void ghost(final ItemStack machine, final int x, final int y, final int z, final int facing,
        final boolean solid) {
        if (ghosts) add(machine, x, y, z, facing, solid);
    }

    @Override
    public void structure(final StructureGhosts.Ghost structure, final int x, final int y, final int z,
        final int facing, final boolean solid) {
        if (ghosts) add(structure, x, y, z, facing, solid);
    }

    @Override
    public void quad(final Vec3 a, final Vec3 b, final Vec3 c, final Vec3 d, final int argb, final int top,
        final boolean through) {
        if (ghosts) return;
        if (argb == top) {
            over(Gizmos.rect(a, b, c, d, GizmoStyle.fill(argb)), through);
            return;
        }
        // A gizmo has one colour: a fading face goes in steps.
        final int steps = 32;
        for (int i = 0; i < steps; i++) {
            final double t0 = (double) i / steps, t1 = (double) (i + 1) / steps;
            final int colour = blend(argb, top, (i + 0.5f) / steps);
            over(Gizmos.rect(a.lerp(d, t0), b.lerp(c, t0), b.lerp(c, t1), a.lerp(d, t1), GizmoStyle.fill(colour)),
                through);
        }
    }

    private static int blend(final int from, final int to, final float t) {
        final int alpha = (int) ((from >>> 24) + ((to >>> 24) - (from >>> 24)) * t);
        return alpha << 24 | from & 0xFFFFFF;
    }

    @Override
    public void line(final Vec3 from, final Vec3 to, final int argb, final float width, final boolean through) {
        if (!ghosts) over(Gizmos.line(from, to, argb, width), through);
    }

    private static void over(final GizmoProperties gizmo, final boolean through) {
        if (through) gizmo.setAlwaysOnTop();
    }
    //#else
    private static final double[] camera = new double[3];

    /** While the world is drawn: its view (the camera's turn), its projection and where the camera is. */
    public static void world(final Matrix4f view, final Matrix4f projection, final Vec3 at) {
        WorldCamera.capture(view, projection, at.x, at.y, at.z);
        frames++;
        camera[0] = at.x;
        camera[1] = at.y;
        camera[2] = at.z;
        final WorldPainter painter = new WorldPainter();
        WorldMarks.draw(painter);
        painter.flush(view);
    }

    /** A vertex relative to the camera, and its colour. */
    private record Point(float x, float y, float z, int argb) {}

    private final java.util.List<Point> faces = new java.util.ArrayList<>(), facesOver = new java.util.ArrayList<>();
    private final java.util.Map<Float, java.util.List<Point>> lines = new java.util.LinkedHashMap<>(),
        linesOver = new java.util.LinkedHashMap<>();

    private static Point point(final Vec3 p, final int argb) {
        return new Point((float) (p.x - camera[0]), (float) (p.y - camera[1]), (float) (p.z - camera[2]), argb);
    }

    @Override
    public void quad(final Vec3 a, final Vec3 b, final Vec3 c, final Vec3 d, final int argb, final int top,
        final boolean through) {
        final java.util.List<Point> into = through ? facesOver : faces;
        into.add(point(a, argb));
        into.add(point(b, argb));
        into.add(point(c, top));
        into.add(point(d, top));
    }

    @Override
    public void line(final Vec3 from, final Vec3 to, final int argb, final float width, final boolean through) {
        final java.util.List<Point> into = (through ? linesOver : lines).computeIfAbsent(width,
            w -> new java.util.ArrayList<>());
        into.add(point(from, argb));
        into.add(point(to, argb));
    }

    @Override
    public void ghost(final ItemStack machine, final int x, final int y, final int z, final int facing,
        final boolean solid) {
        add(machine, x, y, z, facing, solid);
    }

    @Override
    public void structure(final StructureGhosts.Ghost structure, final int x, final int y, final int z,
        final int facing, final boolean solid) {
        add(structure, x, y, z, facing, solid);
    }

    /** The ghosts first; then what shows through, without depth; then what only shows in view. */
    private void flush(final Matrix4f view) {
        if (behind.isEmpty() && over.isEmpty() && faces.isEmpty() && facesOver.isEmpty() && lines.isEmpty()
            && linesOver.isEmpty() && labels.isEmpty()) return;
        pushView(view);
        // The depth first and no colour, then the colour where that depth is: only each ghost's outside shows,
        // whatever order the render type sorts the faces into.
        RenderSystem.colorMask(false, false, false, false);
        ghosts(RenderType.text(TextureAtlas.LOCATION_BLOCKS), behind);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthMask(false);
        ghosts(RenderType.text(TextureAtlas.LOCATION_BLOCKS), behind);
        RenderSystem.depthMask(true);
        ghosts(RenderType.textSeeThrough(TextureAtlas.LOCATION_BLOCKS),
            java.util.List.of(new GhostModel.Placed(0, 0, 0, over)));
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.disableDepthTest();
        draw(VertexFormat.Mode.QUADS, facesOver);
        lines(linesOver);
        RenderSystem.enableDepthTest();
        draw(VertexFormat.Mode.QUADS, faces);
        lines(lines);
        RenderSystem.lineWidth(1);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        labels(view);
        popView();
    }

    /** The labels last, over everything. */
    private void labels(final Matrix4f view) {
        final Font font = Minecraft.getInstance().font;
        final MultiBufferSource.BufferSource buffers = Minecraft.getInstance()
            .renderBuffers()
            .bufferSource();
        for (final Label l : labels) {
            final Matrix4f to = facing(view, l, camera[0], camera[1], camera[2]);
            ghosts(
                RenderType.textSeeThrough(WHITE),
                java.util.List.of(new GhostModel.Placed(camera[0], camera[1], camera[2], panel(l, to, font))));
            font.drawInBatch(l.name(), -font.width(l.name()) / 2f, 0, l.nameColour(), false, to, buffers,
                Font.DisplayMode.SEE_THROUGH, 0, 0xF000F0);
            font.drawInBatch(l.far(), -font.width(l.far()) / 2f, 10, l.farColour(), false, to, buffers,
                Font.DisplayMode.SEE_THROUGH, 0, 0xF000F0);
            buffers.endBatch();
        }
    }

    private static void ghosts(final RenderType type, final java.util.List<GhostModel.Placed> ghosts) {
        if (ghosts.stream()
            .allMatch(
                g -> g.corners()
                    .isEmpty()))
            return;
        final MultiBufferSource.BufferSource buffers = Minecraft.getInstance()
            .renderBuffers()
            .bufferSource();
        final VertexConsumer into = buffers.getBuffer(type);
        for (final GhostModel.Placed g : ghosts) for (final GhostModel.Corner c : g.corners()) textured(
            into,
            (float) (g.x() + c.x() - camera[0]),
            (float) (g.y() + c.y() - camera[1]),
            (float) (g.z() + c.z() - camera[2]),
            c);
        buffers.endBatch(type);
    }

    private static void lines(final java.util.Map<Float, java.util.List<Point>> byWidth) {
        byWidth.forEach((width, points) -> {
            RenderSystem.lineWidth(width);
            draw(VertexFormat.Mode.DEBUG_LINES, points);
        });
    }
    //#endif

    //#if <=1.20.1
    private static void textured(final VertexConsumer into, final float x, final float y, final float z,
        final GhostModel.Corner c) {
        final int argb = c.argb();
        into.vertex(x, y, z)
            .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24)
            .uv(c.u(), c.v())
            .uv2(0xF000F0)
            .endVertex();
    }

    private static void pushView(final Matrix4f view) {
        final PoseStack stack = RenderSystem.getModelViewStack();
        stack.pushPose();
        stack.setIdentity();
        stack.mulPoseMatrix(view);
        RenderSystem.applyModelViewMatrix();
    }

    private static void popView() {
        RenderSystem.getModelViewStack()
            .popPose();
        RenderSystem.applyModelViewMatrix();
    }

    private static void draw(final VertexFormat.Mode mode, final java.util.List<Point> points) {
        if (points.isEmpty()) return;
        final BufferBuilder buffer = Tesselator.getInstance()
            .getBuilder();
        buffer.begin(mode, DefaultVertexFormat.POSITION_COLOR);
        for (final Point p : points) buffer.vertex(p.x, p.y, p.z)
            .color(p.argb >> 16 & 0xFF, p.argb >> 8 & 0xFF, p.argb & 0xFF, p.argb >>> 24)
            .endVertex();
        Tesselator.getInstance()
            .end();
    }
    //#elif <=1.21.1
    private static void textured(final VertexConsumer into, final float x, final float y, final float z,
        final GhostModel.Corner c) {
        into.addVertex(x, y, z)
            .setColor(c.argb())
            .setUv(c.u(), c.v())
            .setLight(0xF000F0);
    }

    private static void pushView(final Matrix4f view) {
        final Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        stack.mul(view);
        RenderSystem.applyModelViewMatrix();
    }

    private static void popView() {
        RenderSystem.getModelViewStack()
            .popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    private static void draw(final VertexFormat.Mode mode, final java.util.List<Point> points) {
        if (points.isEmpty()) return;
        final BufferBuilder buffer = Tesselator.getInstance()
            .begin(mode, DefaultVertexFormat.POSITION_COLOR);
        for (final Point p : points) buffer.addVertex(p.x, p.y, p.z)
            .setColor(p.argb);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
    //#endif
}
