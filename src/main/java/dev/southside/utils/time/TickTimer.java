package dev.southside.utils.time;

public class TickTimer {
   private float tickAccumulator;
   private float tickDelta;
   private long lastUpdateMillis;
   private float millisPerTick;

   public TickTimer(float ticksPerSecond, long startMillis) {
      millisPerTick = 1000.0F / ticksPerSecond;
      lastUpdateMillis = startMillis;
   }

   public float getTickLengthScale() {
      return millisPerTick / 50.0F;
   }

   public void setMultiplier(float multiplier) {
      millisPerTick = 50.0F / multiplier;
   }

   public int update(long nowMillis) {
      tickDelta = (float) (nowMillis - lastUpdateMillis) / millisPerTick;
      lastUpdateMillis = nowMillis;
      tickAccumulator += tickDelta;
      int elapsedTicks = (int) tickAccumulator;
      tickAccumulator -= elapsedTicks;
      return elapsedTicks;
   }
}
