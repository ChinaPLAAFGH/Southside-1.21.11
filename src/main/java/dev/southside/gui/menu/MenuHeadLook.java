package dev.southside.gui.menu;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Keeps pointer-driven head angles finite, even during window and scene transitions. */
final class MenuHeadLook {
    private static final float MAX_YAW = 0.65F;
    private static final float MAX_PITCH = 0.35F;
    private final Matrix4f inversePose = new Matrix4f();
    private final Vector3f head = new Vector3f();
    private final Vector3f direction = new Vector3f();
    private float yaw;
    private float pitch;

    void update(Matrix4f pose, float pointerX, float pointerY, float unit, float response) {
        // One invalid sample must never poison all subsequent animation frames.
        if (!Float.isFinite(yaw)) yaw = 0;
        if (!Float.isFinite(pitch)) pitch = 0;
        if (!Float.isFinite(pointerX) || !Float.isFinite(pointerY)
                || !Float.isFinite(unit) || unit <= 0 || !Float.isFinite(response) || !pose.isFinite()) return;

        float determinant = pose.determinant();
        if (!Float.isFinite(determinant) || Math.abs(determinant) < 1.0E-8F) return;
        pose.transformPosition(head.set(0, -0.3F, 0));
        direction.set(pointerX - head.x, pointerY - head.y, unit * 3);
        inversePose.set(pose).invert().transformDirection(direction);
        if (!head.isFinite() || !direction.isFinite()) return;

        float targetYaw = direction.z < 0 ? (float) Math.atan2(-direction.x, -direction.z) : 0;
        float targetPitch = (float) Math.atan2(direction.y, Math.hypot(direction.x, direction.z));
        float follow = clamp(response, 0, 1);
        yaw += (clamp(targetYaw, -MAX_YAW, MAX_YAW) - yaw) * follow;
        pitch += (clamp(targetPitch, -MAX_PITCH, MAX_PITCH) - pitch) * follow;
    }

    float yaw() { return yaw; }

    float pitch() { return pitch; }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
