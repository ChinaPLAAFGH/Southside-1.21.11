package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.southside.module.Category;
import dev.southside.module.Module;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class OldHitting extends Module {
   public final Dropdown mode = new Dropdown("Mode", "Vanilla",
      "Vanilla", "ModernVanilla", "OneSeven", "Pushdown", "Swang", "Swank", "Swing", "Swong", "SwAing",
      "Remix", "Test", "Test1", "Null", "Jello", "Punch", "Rotate", "Winter", "Circle", "Tap", "Tap2",
      "Slide", "Scale", "Dekael", "Leaked", "Ninja", "Down");
   public final Slider speed = new Slider("Speed", 1.0, -10, 10, 0.1);
   public final Slider blockedX = new Slider("BlockedX", 0, -0.5, 0.5, 0.01);
   public final Slider blockedY = new Slider("BlockedY", 0, -0.5, 0.5, 0.01);
   public final Slider blockedZ = new Slider("BlockedZ", 0, -0.5, 0.5, 0.01);
   public final Slider mouseXOffset = new Slider("X", 0, -0.5, 0.5, 0.01);
   public final Slider mouseYOffset = new Slider("Y", 0, -0.5, 0.5, 0.01);
   public final Slider mouseZOffset = new Slider("Z", 0, -0.5, 0.5, 0.01);
   public final Switch axeItemTransform = new Switch("Axe", false);
   private int animationTicks;

   public OldHitting() {
      super(Category.Render, "OldHitting", "重生之我在1.8。");
   }

   @Override
   public void onEnable() {
      animationTicks = 0;
   }

   public void applyModeTransform(PoseStack matrices, float handSign, float equipProgress, float swingProgress, HumanoidArm arm) {
      matrices.translate(blockedX.asDouble(), blockedY.asDouble(), blockedZ.asDouble());
      float swing = Mth.sin(Mth.sqrt(swingProgress) * (float)Math.PI);
      switch (mode.getCurrentValue()) {
         case "Vanilla" -> {
            translateHeldItem(matrices, handSign, equipProgress);
            applyArmSwing(matrices, handSign, swingProgress);
            matrices.scale(0.9F, 0.9F, 0.9F);
            matrices.translate(-0.2F, 0.126F, 0.2F);
            matrices.mulPose(Axis.XP.rotationDegrees(-102.25F));
            matrices.mulPose(Axis.YP.rotationDegrees(handSign * 15.0F));
            matrices.mulPose(Axis.ZP.rotationDegrees(handSign * 80.0F));
         }
         case "ModernVanilla" -> {
            translateModernItem(matrices, handSign * 0.48F, equipProgress * -0.6F);
            rotate(matrices, Mth.sin(swingProgress * swingProgress * (float)Math.PI) * -20.0F, 0.0F, 1.0F, 0.0F);
            rotate(matrices, swing * -20.0F, 0.0F, 0.0F, 1.0F);
            rotate(matrices, swing * -69.0F, 1.0F, 0.0F, 0.0F);
            rotate(matrices, -80.0F, 1.0F, 0.0F, 0.0F);
            matrices.scale(1.2F, 1.2F, 1.2F);
         }
         case "OneSeven" -> {
            translateHeldItem(matrices, handSign, equipProgress);
            applyArmSwing(matrices, arm == HumanoidArm.RIGHT ? 1.0F : -1.0F, swingProgress);
            applyLegacyBlockPose(matrices, arm);
         }
         case "Pushdown" -> {
            translateHeldItem(matrices, handSign, equipProgress);
            matrices.mulPose(Axis.ZP.rotationDegrees((arm == HumanoidArm.RIGHT ? 1.0F : -1.0F) * swing * 10.0F));
            matrices.mulPose(Axis.XP.rotationDegrees(swing * -35.0F));
            applyLegacyBlockPose(matrices, arm);
         }
         case "Swang", "Swank" -> {
            matrices.translate(-0.1F, 0.15F, 0.0);
            applyBaseItemTransform(matrices, handSign, equipProgress / 2.0F, swingProgress);
            float divisor = mode.isMode("Swang") ? 2.0F : 1.0F;
            rotate(matrices, swing * 30.0F / divisor, -swing, -0.0F, 9.0F);
            rotate(matrices, swing * 40.0F, 1.0F, -swing / divisor, -0.0F);
            applyBlockPose(matrices);
         }
         case "Swing" -> {
            applyBaseItemTransform(matrices, handSign, equipProgress / 2.0F, swingProgress);
            applyBlockPose(matrices);
         }
         case "Swong" -> {
            applyBaseItemTransform(matrices, handSign, equipProgress / 2.0F, 0.0F);
            matrices.translate(0.0F, 0.3F, -0.0F);
            rotate(matrices, -swing * 30.0F, 1.0F, 0.0F, 2.0F);
            rotate(matrices, -swing * 26.0F, 1.5F, (float)(swing / 1.2), 0.0F);
            applyBlockPose(matrices);
         }
         case "SwAing" -> {
            matrices.translate(-0.1F, 0.15F, 0.0);
            matrices.translate(0.1F, -0.2F, 0.0);
            matrices.translate(0.6F, -0.48F, -0.79999995F);
            matrices.mulPose(Axis.YP.rotationDegrees(45.0F));
            rotate(matrices, swing * -40.0F, 1.0F, -0.2F, 0.2F);
            matrices.scale(0.9F, 0.9F, 0.9F);
            applyBlockPose(matrices);
         }
         case "Remix" -> {
            applyBaseItemTransform(matrices, handSign, equipProgress, 0.83F);
            applyBlockPose(matrices);
            float remixSwing = Mth.sin(Mth.sqrt(swingProgress) * 3.83F);
            rotate(matrices, -remixSwing * 43.0F, 58.0F, 23.0F, 45.0F);
         }
         case "Test" -> {
            animationTicks++;
            matrices.translate(0.0F, -0.48F + equipProgress * -0.5F, -0.82F);
            matrices.translate(0.0F, 0.0F, Mth.sin(animationTicks * 0.12F) * 0.15F);
            float offset = swing * 0.05F;
            matrices.translate(0.0F, offset * -0.1F, offset * 0.25F);
            matrices.mulPose(Axis.ZP.rotationDegrees(90.0F));
            matrices.mulPose(Axis.XP.rotationDegrees(-82.0F));
            matrices.scale(1.05F, 1.05F, 1.05F);
         }
         case "Test1" -> {
            applyBaseItemTransform(matrices, handSign, equipProgress, 0.0F);
            applyBlockPose(matrices);
            rotate(matrices, -swing * 70.0F / 2.0F, -2.0F, -0.0F, 2.0F);
            rotate(matrices, -swing * 70.0F, 1.0F, -0.4F, -0.0F);
         }
         case "Null" -> {
            applyBaseItemTransform(matrices, handSign, equipProgress, 0.0F);
            applyBlockPose(matrices);
         }
         case "Jello" -> {
            applyBaseItemTransform(matrices, handSign, equipProgress, 0.0F);
            applyBlockPose(matrices);
            matrices.translate(-0.05F, 0.3F, 0.0F);
            rotate(matrices, -swing * 70.0F / 2.0F, -8.0F, -0.0F, 9.0F);
            rotate(matrices, -swing * 70.0F, 1.0F, -0.4F, -0.0F);
         }
         case "Punch" -> {
            applyBaseItemTransform(matrices, handSign, equipProgress, 0.0F);
            applyBlockPose(matrices);
            matrices.translate(0.1F, 0.2F, 0.3F);
            rotate(matrices, -swing * 30.0F, -5.0F, 0.0F, 9.0F);
            rotate(matrices, -swing * 10.0F, 1.0F, -0.4F, -0.5F);
         }
         case "Rotate" -> {
            animationTicks++;
            matrices.translate(0.7, -0.4F, -0.8F);
            rotate(matrices, 50.0F, 1.0F, 0.0F, 0.0F);
            rotate(matrices, 50.0F, 0.0F, 0.0F, -1.0F);
            rotate(matrices, (float)(animationTicks * 0.2F * speed.asDouble()), 0.0F, 0.0F, 1.0F);
            rotate(matrices, -25.0F, 1.0F, 0.0F, 0.0F);
            matrices.scale(0.9F, 0.9F, 0.9F);
            applyBlockPose(matrices);
         }
         case "Winter" -> {
            matrices.translate(0.56F, -0.52F, -0.71999997F);
            matrices.translate(0.0F, equipProgress * -0.6F, 0.0F);
            rotate(matrices, 45.0F, 0.0F, 1.0F, 0.0F);
            rotate(matrices, swing * -35.0F, 1.0F, 0.0F, 0.0F);
            matrices.scale(0.9F, 0.9F, 0.9F);
            applyBlockPose(matrices);
         }
         case "Circle" -> {
            animationTicks += 2;
            matrices.translate(0.7F, -0.4F, -0.8F);
            rotate(matrices, (float)(animationTicks * 0.2F * speed.asDouble()), 0.0F, 0.0F, 1.0F);
            rotate(matrices, 40.0F, 0.0F, 1.0F, 0.0F);
            rotate(matrices, 34.0F, 1.0F, 0.0F, 0.0F);
            matrices.scale(0.9F, 0.9F, 0.9F);
            applyBlockPose(matrices);
         }
         case "Tap" -> {
            matrices.translate(0.0, -3.5, 0.0);
            matrices.translate(handSign * 0.56F, -0.52F, -0.72F);
            matrices.translate(handSign * 0.56F, -0.22F, -0.71999997F);
            rotate(matrices, 45.0F, 0.0F, 1.0F, 0.0F);
            rotate(matrices, swing * -9.0F, 1.0F, 0.0F, 0.0F);
            rotate(matrices, -9.0F, 0.0F, 0.0F, 1.0F);
            matrices.translate(0.0, 3.2F, 0.0);
            rotate(matrices, -80.0F, 1.0F, 0.0F, 0.0F);
            matrices.scale(2.7F, 2.7F, 2.7F);
         }
         case "Tap2", "Slide" -> {
            translateModernItem(matrices, handSign * 0.648F, equipProgress * -0.6F);
            rotate(matrices, -80.0F, 1.0F, 0.0F, 0.0F);
            if (mode.isMode("Tap2")) {
               rotate(matrices, -swing * 10.0F, 1.0F, -2.0F, 3.0F);
            } else {
               rotate(matrices, -swing * 20.0F, 1.0F, 0.0F, 0.0F);
            }
            matrices.scale(1.2F, 1.2F, 1.2F);
         }
         case "Scale" -> {
            translateModernItem(matrices, handSign * 0.48F, equipProgress * -0.2F);
            rotate(matrices, -80.0F, 1.0F, 0.0F, 0.0F);
            float itemScale = 1.2F - swing * 0.3F;
            matrices.scale(itemScale, itemScale, itemScale);
         }
         case "Dekael", "Leaked" -> {
            matrices.translate(handSign * 0.56F, -0.52F, -0.72F);
            matrices.translate(0.0, equipProgress * -0.6F, 0.0);
            rotateNormalized(matrices, 77.0F, 0.0F, 1.0F, 0.0F);
            rotateNormalized(matrices, -10.0F, 0.0F, 0.0F, 1.0F);
            rotateNormalized(matrices, -80.0F, 1.0F, 0.0F, 0.0F);
            if (mode.isMode("Dekael")) {
               rotateNormalized(matrices, swing * 10.0F, -4.0F, -2.0F, 5.0F);
               rotateNormalized(matrices, swing * 30.0F, 1.0F, 0.0F, -1.0F);
            } else {
               rotateNormalized(matrices, swing * 10.0F, 4.0F, 2.0F, -5.0F);
               rotateNormalized(matrices, swing * 40.0F, -1.0F, 0.0F, 1.0F);
            }
         }
         case "Ninja" -> {
            matrices.translate(handSign * 0.48F, -0.39F, -0.71999997F);
            matrices.translate(0.0, equipProgress * -0.6F, 0.0);
            rotate(matrices, 100.0F, 0.0F, 1.0F, 0.0F);
            rotate(matrices, -50.0F, 0.0F, 0.0F, 1.0F);
            float ninjaSwing = Mth.sin(swingProgress * (float)Math.PI);
            rotate(matrices, ninjaSwing * -10.0F, 0.0F, 1.0F, 0.0F);
            rotate(matrices, ninjaSwing * -30.0F, 0.0F, 0.0F, 1.0F);
            rotate(matrices, ninjaSwing * 109.0F, 1.0F, 0.0F, 0.0F);
            rotate(matrices, -90.0F, 1.0F, 0.0F, 0.0F);
            matrices.scale(1.2F, 1.2F, 1.2F);
         }
         case "Down" -> {
            translateModernItem(matrices, handSign * 0.48F, swing * -0.2F);
            rotate(matrices, -80.0F, 1.0F, 0.0F, 0.0F);
            matrices.scale(1.2F, 1.2F, 1.2F);
         }
      }
   }

   private void translateHeldItem(PoseStack matrices, float handSign, float equipProgress) {
      matrices.translate(handSign * 0.56F, -0.52F + equipProgress * -0.6F, -0.71999997F);
   }

   private void translateModernItem(PoseStack matrices, float x, float equipOffset) {
      matrices.translate(x, -0.55F, -0.71999997F);
      matrices.translate(0.0, equipOffset, 0.0);
      rotate(matrices, 77.0F, 0.0F, 1.0F, 0.0F);
      rotate(matrices, -10.0F, 0.0F, 0.0F, 1.0F);
   }

   private void applyArmSwing(PoseStack matrices, float handSign, float swingProgress) {
      float squaredSwing = Mth.sin(swingProgress * swingProgress * (float)Math.PI);
      float swing = Mth.sin(Mth.sqrt(swingProgress) * (float)Math.PI);
      matrices.mulPose(Axis.YP.rotationDegrees(handSign * (45.0F + squaredSwing * -20.0F)));
      matrices.mulPose(Axis.ZP.rotationDegrees(handSign * swing * -20.0F));
      matrices.mulPose(Axis.XP.rotationDegrees(swing * -80.0F));
      matrices.mulPose(Axis.YP.rotationDegrees(handSign * -45.0F));
   }

   private void applyBaseItemTransform(PoseStack matrices, float handSign, float equipProgress, float swingProgress) {
      translateHeldItem(matrices, handSign, equipProgress);
      matrices.mulPose(Axis.YP.rotation(45.0F));
      applyArmSwing(matrices, handSign, swingProgress);
      matrices.scale(0.9F, 0.9F, 0.9F);
   }

   private void applyLegacyBlockPose(PoseStack matrices, HumanoidArm arm) {
      matrices.mulPose(Axis.XP.rotationDegrees(-102.25F));
      Axis yaw = arm == HumanoidArm.RIGHT ? Axis.YP : Axis.YN;
      Axis roll = arm == HumanoidArm.RIGHT ? Axis.ZP : Axis.ZN;
      matrices.mulPose(yaw.rotationDegrees(13.365F));
      matrices.mulPose(roll.rotationDegrees(78.05F));
   }

   private void applyBlockPose(PoseStack matrices) {
      matrices.mulPose(Axis.YP.rotationDegrees(30.0F));
      matrices.mulPose(Axis.XP.rotationDegrees(-80.0F));
      matrices.mulPose(Axis.YP.rotationDegrees(60.0F));
   }

   private void rotate(PoseStack matrices, float degrees, float axisX, float axisY, float axisZ) {
      matrices.mulPose(new Quaternionf().fromAxisAngleDeg(axisX, axisY, axisZ, degrees));
   }

   private void rotateNormalized(PoseStack matrices, float degrees, float axisX, float axisY, float axisZ) {
      matrices.mulPose(new Quaternionf().fromAxisAngleDeg(new Vector3f(axisX, axisY, axisZ).normalize(), degrees));
   }
}
