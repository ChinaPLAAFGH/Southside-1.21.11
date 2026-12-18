package dev.southside.mixin.input;

import dev.southside.Southside;
import dev.southside.event.events.KeyboardInputPostEvent;
import dev.southside.event.events.MovementInputEvent;
import dev.southside.utils.types.Rotation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import dev.southside.utils.player.PlayerUtils;
import dev.southside.utils.rotation.RotationUtils;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({KeyboardInput.class})
public abstract class MixinKeyboardInput extends ClientInput {
   @Shadow
   @Final
   private Options options;

   @Inject(
      method = {"Lnet/minecraft/client/player/KeyboardInput;tick()V"},
      at = {@At("TAIL")},
      allow = 1
   )
   private void onTickTail(CallbackInfo callbackInfo) {
      this.keyPresses = new Input(
         this.options.keyUp.isDown(),
         this.options.keyDown.isDown(),
         this.options.keyLeft.isDown(),
         this.options.keyRight.isDown(),
         this.options.keyJump.isDown(),
         this.options.keyShift.isDown(),
         this.options.keySprint.isDown()
      );
      updateMovementFromInput();
      MovementInputEvent event = (MovementInputEvent) Southside.INSTANCE.getEventBus().postCancellableEvent(
         new MovementInputEvent(
            this.keyPresses.forward(), this.keyPresses.backward(),
            this.keyPresses.left(), this.keyPresses.right(),
            this.keyPresses.shift(), this.keyPresses.jump(), this.keyPresses.sprint(), false
         )
      );
      this.keyPresses = new Input(
         event.isForward(), event.isBackward(), event.isLeft(), event.isRight(),
         event.isJump(), event.isSneak(), event.isSprint()
      );
      updateMovementFromInput();
      applyMoveFix(event);
      updateMovementFromInput();
      Southside.INSTANCE.getEventBus().dispatch(new KeyboardInputPostEvent());
   }

   @Shadow
   private static float calculateImpulse(boolean positive, boolean negative) {
      return 0.0F;
   }

   @Unique
   private void applyMoveFix(MovementInputEvent event) {
      if (event.isModified() || Minecraft.getInstance().player == null
         || RotationUtils.isStrictMoveFixActive() || !RotationUtils.isSilentMoveFixActive()
         || RotationUtils.getRotation() == null) {
         return;
      }

      Rotation rotation = RotationUtils.getRotationSafely();
      float forwardInput = calculateImpulse(this.keyPresses.forward(), this.keyPresses.backward());
      float sidewaysInput = calculateImpulse(this.keyPresses.left(), this.keyPresses.right());
      if (forwardInput == 0.0F && sidewaysInput == 0.0F) return;
      float inputStrength = Math.max(Math.abs(forwardInput), Math.abs(sidewaysInput));
      double yawDifference = PlayerUtils.wrapDegrees(
         PlayerUtils.getMovementYawFromInput(forwardInput, sidewaysInput) - rotation.yaw
      );
      double absoluteYawDifference = Math.abs(yawDifference);
      float forward = 0.0F;
      float sideways = 0.0F;
      if (absoluteYawDifference <= 67.5) {
         forward++;
      } else if (absoluteYawDifference >= 112.5) {
         forward--;
      }
      if (yawDifference >= 22.5 && yawDifference <= 157.5) {
         sideways--;
      } else if (yawDifference <= -22.5 && yawDifference >= -157.5) {
         sideways++;
      }
      forward *= inputStrength;
      sideways *= inputStrength;
      this.keyPresses = new Input(
         forward == 1.0F, forward != 1.0F && forward != 0.0F,
         sideways == 1.0F, sideways != 1.0F && sideways != 0.0F,
         event.isJump(), event.isSneak(), event.isSprint()
      );
   }

   @Unique
   private void updateMovementFromInput() {
      float forward = calculateImpulse(this.keyPresses.forward(), this.keyPresses.backward());
      float sideways = calculateImpulse(this.keyPresses.left(), this.keyPresses.right());
      this.moveVector = new net.minecraft.world.phys.Vec2(sideways, forward).normalized();
   }
}
