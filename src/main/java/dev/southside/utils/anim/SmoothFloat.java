package dev.southside.utils.anim;

import dev.southside.utils.time.TickTimer;

public class SmoothFloat {
   private float value;
   private float previousValue;
   private static TickTimer easingTimer;

   public SmoothFloat(float initialValue) {
      value = initialValue;
   }

   public float getValue() {
      return value;
   }

   public float getEasedValue() {
      return ease(value, previousValue);
   }

   public void setPreviousValue(float previousValue) {
      this.previousValue = previousValue;
   }

   public void setValueImmediate(float value) {
      previousValue = value;
      this.value = value;
   }

   public void animateTo(float target, double speed) {
      if (speed == 0.0) {
         return;
      }
      previousValue = value;
      double step = Math.max((Math.abs(target - value) * 0.35F) / (10.0 / speed), 0.05);
      if (speed <= 0.0) {
         step = -speed;
      }
      value = approach(target, value, step);
      if (Math.abs(target - value) <= 0.05) {
         value = target;
      }
   }

   public static float approach(float target, float current, double step) {
      float difference = current - target;
      double movement = step * 3.0;
      if (difference > step) {
         current -= (float) (movement - 0.005);
         if (current < target) {
            current = target;
         }
      } else if (difference < -step) {
         current += (float) (movement + 0.005);
         if (current > target) {
            current = target;
         }
      } else {
         current = target;
      }
      return current;
   }

   public static float ease(double current, double previous) {
      if (easingTimer == null) {
         easingTimer = new TickTimer(20.0F, System.currentTimeMillis());
      }
      float elapsedTicks = easingTimer.update(System.currentTimeMillis());
      return (float) (current * elapsedTicks + previous * (1.0F - elapsedTicks));
   }
}
