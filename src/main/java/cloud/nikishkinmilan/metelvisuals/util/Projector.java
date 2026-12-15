package cloud.nikishkinmilan.metelvisuals.util;

import java.util.Optional;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.Window;
import net.minecraft.util.math.Vec3d;

/**
 * Projects world-space points into scaled-GUI screen coordinates.
 * One instance is built per world-render frame from the live camera and FOV,
 * then handed to modules through {@code RenderWorldEvent}; the projection
 * math itself is pure.
 */
public final class Projector {
    private final Matrix4f viewProjection;
    private final int screenWidth;
    private final int screenHeight;
    private final Vec3d cameraPos;

    private Projector(Matrix4f viewProjection, int screenWidth, int screenHeight, Vec3d cameraPos) {
        this.viewProjection = viewProjection;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        this.cameraPos = cameraPos;
    }

    /** Captures the projection state for the current frame. */
    public static Projector of(GameRenderer gameRenderer, Camera camera, Window window) {
        // View rotation is the inverse of the camera orientation; the
        // translation moves world points into camera-relative space.
        Quaternionf inverseRotation = camera.getRotation().conjugate(new Quaternionf());
        Vec3d cameraPos = camera.getCameraPos();
        Matrix4f view = new Matrix4f().rotation(inverseRotation)
                .translate((float) -cameraPos.x, (float) -cameraPos.y, (float) -cameraPos.z);

        float fovDegrees = gameRenderer.getClient().options.getFov().getValue().floatValue();
        Matrix4f projection = gameRenderer.getBasicProjectionMatrix(fovDegrees);

        Matrix4f viewProjection = new Matrix4f(projection).mul(view);
        return new Projector(viewProjection, window.getScaledWidth(), window.getScaledHeight(), cameraPos);
    }

    public Vec3d cameraPos() {
        return cameraPos;
    }

    public int screenWidth() {
        return screenWidth;
    }

    public int screenHeight() {
        return screenHeight;
    }

    public double distanceTo(double x, double y, double z) {
        return cameraPos.distanceTo(new Vec3d(x, y, z));
    }

    /**
     * Projects a world point to screen space. Empty when the point is behind
     * the camera.
     */
    public Optional<Vec2> project(double x, double y, double z) {
        Vector4f clip = new Vector4f((float) x, (float) y, (float) z, 1.0f);
        viewProjection.transform(clip);
        // w is the view-space depth: points behind the camera have w <= 0
        // and cannot be projected meaningfully.
        if (clip.w() <= 0.05f) {
            return Optional.empty();
        }
        float ndcX = clip.x() / clip.w();
        float ndcY = clip.y() / clip.w();
        return Optional.of(new Vec2(
                (ndcX * 0.5f + 0.5f) * screenWidth,
                (1.0f - (ndcY * 0.5f + 0.5f)) * screenHeight));
    }

    /** Screen-space point in scaled GUI pixels. */
    public record Vec2(float x, float y) {
        public int xi() {
            return Math.round(x);
        }

        public int yi() {
            return Math.round(y);
        }
    }
}
