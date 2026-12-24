package com.gtnhplanner.compat.mc;

import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.joml.Vector4f;

//#if >=26.1.2
import net.minecraft.client.renderer.state.level.CameraEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import com.mojang.math.Axis;
//#endif

/**
 * Where points of the world fall on the screen, as GLU's projection gave 1.7.10: taken once a frame from the camera the
 * world is drawn with. Up to 1.21.1 each loader hands the matrices over as the world is drawn ({@link #capture}); from
 * 26.1 the frame's camera is read from the game's render state.
 */
public final class WorldCamera {

    private WorldCamera() {}

    private static final Matrix4f VIEW_PROJECTION = new Matrix4f();
    private static double x, y, z;
    private static boolean known;

    //#if <=1.21.1
    /** The camera as the world was just drawn with: its view (turn only), its projection and where it is. */
    public static void capture(final Matrix4f view, final Matrix4f projection, final double cameraX,
        final double cameraY, final double cameraZ) {
        VIEW_PROJECTION.set(projection)
            .mul(view);
        x = cameraX;
        y = cameraY;
        z = cameraZ;
        known = true;
    }
    //#endif

    /** Takes this frame's camera, before the HUD asks where things are. False while none is known. */
    public static boolean frame() {
        final Minecraft mc = Minecraft.getInstance();
        //#if >=26.2
        final CameraRenderState camera = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        //#elif >=26.1.2
        final CameraRenderState camera = mc.gameRenderer.getGameRenderState().levelRenderState.cameraRenderState;
        //#endif
        //#if >=26.1.2
        known = camera.initialized;
        if (!known) return false;
        x = camera.pos.x;
        y = camera.pos.y;
        z = camera.pos.z;
        // The projection as the world is drawn with: the walking bob over it, as the game adds it.
        VIEW_PROJECTION.set(camera.projectionMatrix);
        final CameraEntityRenderState player = camera.entityRenderState;
        if (mc.options.bobView()
            .get() && player.isPlayer) {
            final float walk = player.backwardsInterpolatedWalkDistance, bob = player.bob;
            final float step = walk * (float) Math.PI;
            VIEW_PROJECTION
                .translate((float) Math.sin(step) * bob * 0.5f, -Math.abs((float) Math.cos(step) * bob), 0)
                .rotate(Axis.ZP.rotationDegrees((float) Math.sin(step) * bob * 3))
                .rotate(Axis.XP.rotationDegrees(Math.abs((float) Math.cos(step - 0.2f) * bob) * 5));
        }
        VIEW_PROJECTION.mul(camera.viewRotationMatrix);
        //#endif
        return known && mc.level != null;
    }

    /** Where the camera is now, whatever the HUD has drawn. */
    public static net.minecraft.world.phys.Vec3 eye() {
        //#if >=26.2
        return Minecraft.getInstance().gameRenderer.mainCamera()
            .position();
        //#elif >=26.1.2
        return Minecraft.getInstance().gameRenderer.getMainCamera()
            .position();
        //#else
        return Minecraft.getInstance().gameRenderer.getMainCamera()
            .getPosition();
        //#endif
    }

    public static double x() {
        return x;
    }

    public static double y() {
        return y;
    }

    public static double z() {
        return z;
    }

    private static Vector4f clip(final double px, final double py, final double pz) {
        return VIEW_PROJECTION.transform(new Vector4f((float) (px - x), (float) (py - y), (float) (pz - z), 1));
    }

    /** A point's GUI position {x, y} on a screen of that size, or null when it is behind the camera. */
    @Nullable
    public static float[] project(final double px, final double py, final double pz, final int width,
        final int height) {
        final Vector4f c = clip(px, py, pz);
        if (c.w <= 0.05f) return null;
        return new float[] { (c.x / c.w + 1) / 2 * width, (1 - c.y / c.w) / 2 * height };
    }

    /** How far in front of the camera a point is, negative in front (as a camera looking down its -z). */
    public static float eyeZ(final double px, final double py, final double pz) {
        return -clip(px, py, pz).w;
    }
}
