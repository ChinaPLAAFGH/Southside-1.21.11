package dev.southside.mixin.render;

import dev.southside.world.MenuIslandVisitor;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives the menu island's visitor the same "seated on the edge" pose the main menu shows.
 *
 * <p>{@code PlayerEntityModel#setAngles} runs once per frame after the renderer has reset every
 * model part, so the pose is rebuilt from scratch on each frame and cannot accumulate.
 */
@Mixin(PlayerModel.class)
public abstract class MixinPlayerEntityModel {
    @Unique private static final float SOUTHSIDE_SEATED_LEAN = -0.16F;
    @Unique private static final float SOUTHSIDE_RESTING_ARM_PITCH = 0.28F;
    @Unique private static final float SOUTHSIDE_SEATED_LEG_PITCH = -0.70F;
    @Unique private static final float SOUTHSIDE_LEAN_SIN = (float) Math.sin(SOUTHSIDE_SEATED_LEAN);
    @Unique private static final float SOUTHSIDE_LEAN_COS = (float) Math.cos(SOUTHSIDE_SEATED_LEAN);

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void southside$seatMenuVisitor(AvatarRenderState state, CallbackInfo callback) {
        if (!MenuIslandVisitor.isSeated(state.id)) return;
        PlayerModel model = (PlayerModel) (Object) this;
        southside$leanUpperPart(model.body);
        southside$leanUpperPart(model.head);
        southside$leanUpperPart(model.leftArm);
        southside$leanUpperPart(model.rightArm);
        model.body.xRot = SOUTHSIDE_SEATED_LEAN;
        model.leftArm.zRot = -0.08F;
        model.rightArm.zRot = 0.08F;
        model.leftArm.xRot = SOUTHSIDE_RESTING_ARM_PITCH;
        model.rightArm.xRot = SOUTHSIDE_RESTING_ARM_PITCH;
        // Legs hang diagonally over the edge with a small idle sway, exactly like the menu preview.
        float sway = (float) Math.sin((System.currentTimeMillis() % 40000L) * 0.0016F) * 0.035F;
        model.leftLeg.xRot = SOUTHSIDE_SEATED_LEG_PITCH + sway;
        model.rightLeg.xRot = SOUTHSIDE_SEATED_LEG_PITCH - sway;
        model.leftLeg.yRot = -0.31415927F;
        model.rightLeg.yRot = 0.31415927F;
        model.leftLeg.zRot = -0.07853982F;
        model.rightLeg.zRot = 0.07853982F;
    }

    @Unique
    private static void southside$leanUpperPart(ModelPart part) {
        // Lean around the hips, keeping the seat and legs anchored to the island edge.
        float relativeY = part.y - 12.0F;
        float z = part.z;
        part.y = 12.0F + relativeY * SOUTHSIDE_LEAN_COS - z * SOUTHSIDE_LEAN_SIN;
        part.z = relativeY * SOUTHSIDE_LEAN_SIN + z * SOUTHSIDE_LEAN_COS;
    }
}
