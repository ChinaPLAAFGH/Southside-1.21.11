package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.module.Category;
import dev.southside.module.Module;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

public final class MotionCamera extends Module {
   private static final double MAX_FRAME_SECONDS = 0.05;
   private static final double STILL_DISTANCE_SQUARED = 0.000004;
   private static final double SNAP_DISTANCE_SQUARED = 64.0;
   private static final double PULL_RATE = 5.0;
   private static final float DISTANCE_EPSILON = 0.001F;

   public final Slider followSpeed = new Slider("Follow Speed", 0.12F, 0.0F, 1.0F, 0.01F);
   public final Slider distance = new Slider("Camera Distance", 4.0F, 1.0F, 8.0F, 0.1F);

   private BlockGetter world;
   private Entity focus;
   private Vec3 lastEyePosition;
   private Vec3 anchor;
   private long lastFrame;
   private float currentDistance;

   public MotionCamera() {
      super(Category.Render, "MotionCamera", "运动相机：第三人称镜头带惯性跟随，切换视角时平滑拉远或收回。");
   }

   public Vec3 update(BlockGetter world, Entity focus, Vec3 eyes, boolean thirdPerson) {
      if (this.world != world || this.focus != focus) {
         reset();
         this.world = world;
         this.focus = focus;
      }

      long now = System.nanoTime();
      double seconds = lastEyePosition == null ? 1.0 / 60.0
         : Mth.clamp((now - lastFrame) * 1e-9, 0.0, MAX_FRAME_SECONDS);
      lastFrame = now;

      if (!thirdPerson || lastEyePosition == null || lastEyePosition.distanceToSqr(eyes) > SNAP_DISTANCE_SQUARED) {
         anchor = eyes;
      } else {
         double errorSquared = anchor.distanceToSqr(eyes);
         if (errorSquared > STILL_DISTANCE_SQUARED) {
            double speed = Mth.clamp(followSpeed.getValue().doubleValue(), 0.0, 1.0);
            double curved = speed * speed * speed;
            double rate = 0.18 + curved * 14.0 + Math.min(Math.sqrt(errorSquared), 6.0) * (0.35 + curved * 4.5);
            anchor = anchor.lerp(eyes, -Math.expm1(-rate * seconds));
         }
      }
      lastEyePosition = eyes;

      float targetDistance = thirdPerson ? Mth.clamp(distance.getValue().floatValue(), 1.0F, 8.0F) : 0.0F;
      currentDistance = Mth.lerp((float)-Math.expm1(-PULL_RATE * seconds), currentDistance, targetDistance);
      if (Math.abs(currentDistance - targetDistance) < DISTANCE_EPSILON) {
         currentDistance = targetDistance;
      }
      return anchor;
   }

   public float getCurrentDistance() {
      return currentDistance;
   }

   public void reset() {
      world = null;
      focus = null;
      lastEyePosition = null;
      anchor = null;
      lastFrame = 0L;
      currentDistance = 0.0F;
   }

   @Override
   public void onDisable() {
      reset();
   }
}
