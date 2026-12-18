package dev.southside.utils;

public final class TimerUtil {
   public long lastTime = -1L;

   public boolean hasElapsed(long delayMillis) {
      return System.currentTimeMillis() - this.lastTime > delayMillis;
   }

   public boolean hasPassed(long delayMillis) {
      return System.currentTimeMillis() >= this.lastTime + delayMillis;
   }

   public long getRemaining(long delayMillis) {
      return delayMillis + this.lastTime - System.currentTimeMillis();
   }

   public long getElapsedMillis() {
      return System.currentTimeMillis() - this.lastTime;
   }

   public void setLastTime(long timestampMillis) {
      this.lastTime = timestampMillis;
   }

   public void reset() {
      this.lastTime = System.currentTimeMillis();
   }
}
