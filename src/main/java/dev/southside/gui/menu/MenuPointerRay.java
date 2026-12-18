package dev.southside.gui.menu;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Orthographic GUI ray; its hit fraction is comparable across different model transforms. */
record MenuPointerRay(Vec3 start, Vec3 end) {
    static MenuPointerRay fromScreen(Matrix4f inverse, double x, double y) {
        if (!Float.isFinite((float) x) || !Float.isFinite((float) y) || !inverse.isFinite()) return null;
        // Positive GUI Z is closer to the viewer. Cover the entire miniature scene.
        Vector3f near = inverse.transformPosition(new Vector3f((float) x, (float) y, 4096));
        Vector3f far = inverse.transformPosition(new Vector3f((float) x, (float) y, -4096));
        if (!near.isFinite() || !far.isFinite() || near.equals(far)) return null;
        return new MenuPointerRay(new Vec3(near.x, near.y, near.z), new Vec3(far.x, far.y, far.z));
    }

    double fraction(Vec3 point) {
        Vec3 direction = end.subtract(start);
        return point.subtract(start).dot(direction) / direction.lengthSqr();
    }
}
