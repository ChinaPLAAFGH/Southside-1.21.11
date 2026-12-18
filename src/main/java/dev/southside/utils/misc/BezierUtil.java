package dev.southside.utils.misc;

import dev.southside.utils.MinecraftInstance;

public class BezierUtil {
   private final TimerUtil timer;
   private final float speed;
   private float prevValue;
   private float scale;
   public float target;
   private boolean frozen;
   private float frozenValue;

   public BezierUtil(float speed, float value) {
      this.speed = speed;
      this.timer = new TimerUtil();
      this.update(value);
      this.set(value);
   }

   public void update(float target) {
      if (this.target != target) {
         this.prevValue = this.get();
         this.timer.reset();
         this.scale = target - this.prevValue;
         this.target = target;
      }
   }

   public void set(float value) {
      this.timer.reset();
      this.prevValue = value;
      this.scale = this.target - this.prevValue;
   }

   public float get() {
      if (this.frozen) {
         return this.frozenValue;
      }
      long elapsedMillis = this.timer.elapsedMillis();
      return this.prevValue + this.scale * ease(Math.min((float)elapsedMillis / 1000.0F * this.speed, 1.0F));
   }

   public void freeze() {
      this.frozen = false;
      this.frozenValue = this.get();
      this.frozen = true;
   }

   private static float ease(float t) {
      t = 1.0F - t;
      float p0 = 0.0F;
      float p1 = 0.01F;
      float p2 = 0.0F;
      float p3 = 1.0F;
      float tt = t * t;
      float ttt = tt * t;
      float q0 = -p0 * ttt + 3.0F * p0 * tt - 3.0F * p0 * t + p0;
      float q1 = 3.0F * p1 * ttt - 6.0F * p1 * tt + 3.0F * p1 * t;
      float q2 = -3.0F * p2 * ttt + 3.0F * p2 * tt;
      float q3 = p3 * ttt;
      return 1.0F - (q0 + q1 + q2 + q3);
   }

   public static double approachWithLimit(double current, double target, double speed) {
      boolean increasing = target > current;
      double step = speed * 10.0;
      if (Math.abs(Math.max(target, current) - Math.min(target, current)) <= step) {
         return target;
      }
      return current + (increasing ? step : -step);
   }

   public static double lerpByFactor(double current, double target, double factor) {
      if (factor >= 1.0) {
         return target;
      }
      return factor == 0.0 ? current : lerpAbsolute(current, target, factor);
   }

   public static double lerpAbsolute(double current, double target, double factor) {
      boolean increasing = target > current;
      double distance = Math.max(target, current) - Math.min(target, current);
      if (Math.abs(distance) <= 0.001) {
         return target;
      }
      double step = distance * factor;
      return current + (increasing ? step : -step);
   }

   public static double lerpByTickDelta(double current, double target, double factor) {
      if (Math.max(target, current) - Math.min(target, current) < 0.001) {
         return target;
      }
      int direction = factor < 0.0 ? -1 : 1;
      if (direction == -1) {
         factor *= -1.0;
      }
      double delta = target - current;
      double step = delta * (double)MinecraftInstance.client.getDeltaTracker().getGameTimeDeltaPartialTick(false) * factor;
      return current + clampStep(delta, step) * (double)direction;
   }

   public static double lerpByFactorClamped(double current, double target, double factor) {
      if (Math.max(target, current) - Math.min(target, current) < 0.001) {
         return target;
      }
      int direction = factor < 0.0 ? -1 : 1;
      if (direction == -1) {
         factor *= -1.0;
      }
      double delta = target - current;
      double step = delta * factor;
      return current + clampStep(delta, step) * (double)direction;
   }

   public static double lerpFpsScaled(double current, double target, double factor) {
      if (Math.max(target, current) - Math.min(target, current) < 0.001) {
         return target;
      }
      int direction = factor < 0.0 ? -1 : 1;
      if (direction == -1) {
         factor *= -1.0;
      }
      double delta = target - current;
      double step = delta
         * (double)MinecraftInstance.client.getDeltaTracker().getGameTimeDeltaPartialTick(false)
         / (1.0 / factor * (Math.min(240.0, (double)MinecraftInstance.client.getFps()) / 240.0));
      return current + clampStep(delta, step) * (double)direction;
   }

   private static double clampStep(double delta, double step) {
      if (delta < 0.0 && step < delta) {
         return delta;
      }
      if (delta > 0.0 && step >= delta) {
         return delta;
      }
      return step;
   }
}
