package dev.southside.gui.hud;

/** Positions are relative to the leftmost slot, independent of window size. */
final class HotbarSelection {
   private static final long SLIDE_NANOS = 150_000_000L;
   private int target = -1;
   private float from;
   private long started;

   float offset(int next, boolean animate, long now) {
      if (!animate || target < 0) {
         from = target = next;
         started = now;
         return next;
      }
      if (from == target && next == target) return target;
      float t = Math.clamp((float)(now - started) / SLIDE_NANOS, 0.0F, 1.0F);
      float current = t >= 1.0F ? target : from + (target - from) * (1.0F - (float)Math.cos(t * Math.PI / 2.0));
      if (next != target) {
         from = current;
         target = next;
         started = now;
      } else if (t >= 1.0F) {
         from = target;
      }
      return current;
   }
}
