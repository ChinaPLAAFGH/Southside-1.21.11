package dev.southside.gui.menu;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Fixed-size player preview, including its animation and pointer interactions. */
public final class MenuPlayerPreview {
    private static final int LIGHT = LightTexture.FULL_BRIGHT;
    private static final float SEATED_LEAN = -0.16F;
    private static final float LEAN_SIN = (float) Math.sin(SEATED_LEAN);
    private static final float LEAN_COS = (float) Math.cos(SEATED_LEAN);
    private static final float RESTING_ARM_PITCH = 0.28F;
    private static final float SEATED_LEG_PITCH = -0.70F;
    private final MenuSkin skin = new MenuSkin();
    private final MenuHeadLook look = new MenuHeadLook();
    private final MenuHeartParticles hearts = new MenuHeartParticles();
    private final Matrix4f headPose = new Matrix4f();
    private final Vector3f point = new Vector3f();
    private final List<HitPart> hitParts = new ArrayList<>();
    private EntityModelSet loadedModels;
    private PlayerModel slimModel;
    private float unit = 1;
    private float pointerX, pointerY, follow;
    private float visibility = 1;
    private long waveStarted = -10000;
    private boolean showPlayer;
    private boolean hitBoxValid;
    private boolean pointerCaptured;
    private ClickTarget pressedTarget;
    private double pointerTravel;
    private float headLeft, headTop, headRight, headBottom;
    private float groinLeft, groinTop, groinRight, groinBottom;
    private long hurtAt = -10000;

    public void update(float mouseX, float mouseY, boolean showPlayer, long now, float dt) {
        this.showPlayer = showPlayer;
        pointerX = mouseX;
        pointerY = mouseY;
        float frameTime = Float.isFinite(dt) ? Mth.clamp(dt, 0, 0.05F) : 0;
        follow = 1 - (float) Math.exp(-frameTime * 9);
        visibility += ((showPlayer ? 1 : 0) - visibility) * follow;
        if (!showPlayer) releasePointer();
    }

    public void render(PoseStack matrices, MultiBufferSource consumers, float time, long now, float unit) {
        this.unit = Math.max(1, unit);
        hitBoxValid = false;
        hitParts.clear();
        if (visibility <= 0.005F) return;

        EntityModelSet models = Minecraft.getInstance().getEntityModels();
        if (models != loadedModels) {
            loadedModels = models;
            slimModel = new PlayerModel(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        }
        PlayerSkin textures = skin.get();
        PlayerModel model = slimModel;
        model.resetPose();
        model.setAllVisible(true);
        applySeatedPose(model);
        // Let the legs hang diagonally over the edge, with only a small idle movement.
        model.leftLeg.xRot = SEATED_LEG_PITCH + (float) Math.sin(time * 1.6F) * 0.035F;
        model.rightLeg.xRot = SEATED_LEG_PITCH + (float) Math.sin(time * 1.6F + Math.PI) * 0.035F;
        model.leftLeg.yRot = -0.31415927F;
        model.rightLeg.yRot = 0.31415927F;
        model.leftLeg.zRot = -0.07853982F;
        model.rightLeg.zRot = 0.07853982F;
        applyWave(model.rightArm, now - waveStarted);

        matrices.pushPose();
        try {
            matrices.translate(0.55F, 0.82F - (1 - visibility) * 0.35F, 1.10F);
            matrices.scale(visibility, -visibility, -visibility);
            headPose.set(matrices.last().pose()).translate(
                    model.head.x / 16F, model.head.y / 16F, model.head.z / 16F);
            look.update(headPose, pointerX, pointerY, this.unit, follow);
            model.head.yRot = look.yaw();
            model.head.xRot = look.pitch();
            updateGroinHitBox(matrices.last().pose());
            updateHeadHitBox(matrices, model.head);
            updatePartHitBoxes(matrices, model);
            int overlay = now - hurtAt < 450 ? OverlayTexture.pack(0, true) : OverlayTexture.NO_OVERLAY;
            model.renderToBuffer(matrices, consumers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.entityCutoutNoCull(textures.body().texturePath())),
                    LIGHT, overlay, 0xFFFFFFFF);
            hitBoxValid = true;
        } finally {
            matrices.popPose();
        }
    }

    public void renderEffects(GuiGraphics context, long now) {
        if (showPlayer && hitBoxValid) {
            hearts.render(context, now, (headLeft + headRight) * 0.5F, headTop, unit);
        }
    }

    private static void applyWave(ModelPart arm, long elapsed) {
        if (elapsed < 0 || elapsed >= 1800) return;
        float lift = smoothStep(elapsed / 300F);
        float settle = 1 - smoothStep((elapsed - 1350) / 450F);
        float weight = lift * settle;
        // Raise one hand, wave three times, then return to the supported resting pose.
        float phase = Mth.clamp((elapsed - 300) / 1050F, 0, 1);
        arm.xRot = Mth.lerp(weight, RESTING_ARM_PITCH, -2.40F);
        arm.zRot += weight * (0.28F + (float) Math.sin(phase * Math.PI * 6) * 0.24F);
    }

    private static float smoothStep(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void applySeatedPose(PlayerModel model) {
        // Lean around the hips, keeping the seat and legs anchored to the island edge.
        leanUpperPart(model.body);
        leanUpperPart(model.head);
        leanUpperPart(model.leftArm);
        leanUpperPart(model.rightArm);
        model.body.xRot = SEATED_LEAN;
        model.leftArm.zRot = -0.08F;
        model.rightArm.zRot = 0.08F;
        model.leftArm.xRot = RESTING_ARM_PITCH;
        model.rightArm.xRot = RESTING_ARM_PITCH;
    }

    private static void leanUpperPart(ModelPart part) {
        float relativeY = part.y - 12;
        float z = part.z;
        part.y = 12 + relativeY * LEAN_COS - z * LEAN_SIN;
        part.z = relativeY * LEAN_SIN + z * LEAN_COS;
    }

    public float visibility() {
        return visibility;
    }

    private void updateGroinHitBox(Matrix4f pose) {
        groinLeft = groinTop = Float.POSITIVE_INFINITY;
        groinRight = groinBottom = Float.NEGATIVE_INFINITY;
        for (int x = -1; x <= 1; x += 2) {
            for (int y = -1; y <= 1; y += 2) {
                for (int z = -1; z <= 1; z += 2) {
                    pose.transformPosition(point.set(x * 0.22F, y > 0 ? 0.94F : 0.63F, z * 0.15F));
                    groinLeft = Math.min(groinLeft, point.x);
                    groinRight = Math.max(groinRight, point.x);
                    groinTop = Math.min(groinTop, point.y);
                    groinBottom = Math.max(groinBottom, point.y);
                }
            }
        }
    }

    private void updateHeadHitBox(PoseStack matrices, ModelPart head) {
        headLeft = headTop = Float.POSITIVE_INFINITY;
        headRight = headBottom = Float.NEGATIVE_INFINITY;
        matrices.pushPose();
        try {
            // Use the rendered head transform, including pointer tracking and the hat layer.
            head.translateAndRotate(matrices);
            Matrix4f pose = matrices.last().pose();
            for (int x = -1; x <= 1; x += 2) {
                for (int y = -1; y <= 1; y += 2) {
                    for (int z = -1; z <= 1; z += 2) {
                        pose.transformPosition(point.set(x * 4.5F / 16F,
                                (y > 0 ? 0.5F : -8.5F) / 16F, z * 4.5F / 16F));
                        headLeft = Math.min(headLeft, point.x);
                        headRight = Math.max(headRight, point.x);
                        headTop = Math.min(headTop, point.y);
                        headBottom = Math.max(headBottom, point.y);
                    }
                }
            }
        } finally {
            matrices.popPose();
        }
    }

    private void updatePartHitBoxes(PoseStack matrices, PlayerModel model) {
        model.root().visit(matrices, (entry, path, index, cuboid) -> {
            float minX = Float.POSITIVE_INFINITY, minY = minX, minZ = minX;
            float maxX = Float.NEGATIVE_INFINITY, maxY = maxX, maxZ = maxX;
            // Actual vertices include the skin's jacket, sleeves and hat dilation.
            for (var side : cuboid.polygons) {
                for (var vertex : side.vertices()) {
                    Vector3f position = new Vector3f(vertex.x(), vertex.y(), vertex.z());
                    minX = Math.min(minX, position.x);
                    minY = Math.min(minY, position.y);
                    minZ = Math.min(minZ, position.z);
                    maxX = Math.max(maxX, position.x);
                    maxY = Math.max(maxY, position.y);
                    maxZ = Math.max(maxZ, position.z);
                }
            }
            if (!Float.isFinite(minX)) return;
            Matrix4f inverse = new Matrix4f(entry.pose()).invert();
            if (!inverse.isFinite()) return;
            hitParts.add(new HitPart(inverse,
                    new AABB(minX / 16F, minY / 16F, minZ / 16F, maxX / 16F, maxY / 16F, maxZ / 16F),
                    path.equals("/head") || path.startsWith("/head/")));
        });
    }

    double hitFraction(double x, double y) {
        PlayerHit hit = pick(x, y);
        return hit == null ? Double.POSITIVE_INFINITY : hit.fraction;
    }

    private PlayerHit pick(double x, double y) {
        if (!canInteract()) return null;
        PlayerHit closest = null;
        for (HitPart part : hitParts) {
            MenuPointerRay ray = MenuPointerRay.fromScreen(part.inverse, x, y);
            if (ray == null) continue;
            var intersection = part.bounds.clip(ray.start(), ray.end());
            if (intersection.isEmpty()) continue;
            double fraction = ray.fraction(intersection.get());
            if (closest != null && fraction >= closest.fraction) continue;
            ClickTarget target = part.head ? ClickTarget.HEAD : ClickTarget.BODY;
            if (!part.head && x >= groinLeft && x <= groinRight && y >= groinTop && y <= groinBottom) {
                target = ClickTarget.GROIN;
            }
            closest = new PlayerHit(fraction, target);
        }
        return closest;
    }

    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return false;
        PlayerHit hit = pick(x, y);
        if (hit == null) return false;
        pointerCaptured = true;
        pointerTravel = 0;
        // Capture the target at press time so head tracking cannot change it during the click.
        pressedTarget = hit.target;
        return true;
    }

    public boolean mouseDragged(double deltaX, double deltaY) {
        if (!pointerCaptured) return false;
        // Movement only distinguishes a drag from a click; the preview never rotates.
        pointerTravel += Math.abs(deltaX) + Math.abs(deltaY);
        return true;
    }

    public boolean mouseReleased(int button) {
        if (!pointerCaptured || button != 0) return false;
        pointerCaptured = false;
        if (!canInteract()) return true;
        if (pointerTravel < 4) {
            long now = Util.getMillis();
            switch (pressedTarget) {
                case HEAD -> hearts.emit(now);
                case GROIN -> {
                    hurtAt = now;
                    waveStarted = -10000;
                }
                case BODY -> waveStarted = now;
            }
        }
        return true;
    }

    public void releasePointer() {
        pointerCaptured = false;
        pressedTarget = null;
        hitBoxValid = false;
        hitParts.clear();
        waveStarted = -10000;
        hearts.clear();
    }

    private boolean canInteract() {
        return showPlayer && hitBoxValid && visibility >= 0.8F;
    }

    private enum ClickTarget { HEAD, BODY, GROIN }

    private record HitPart(Matrix4f inverse, AABB bounds, boolean head) {}
    private record PlayerHit(double fraction, ClickTarget target) {}
}
