package dev.southside.gui.animation;


public class EasedValue {
   public Easing easing;
   public long duration;
   public long lastUpdateTime;
   public long startTime;
   public double startValue;
   public double targetValue = Double.NaN;
   public double currentValue;
   public boolean finished;

   public EasedValue(Easing easing, long durationMillis) {
      this.easing = easing;
      this.startTime = System.currentTimeMillis();
      this.duration = durationMillis;
   }

   public double getValueAnimated(double targetValue) {
      this.lastUpdateTime = System.currentTimeMillis();
      if (this.targetValue != targetValue) {
         if (!Double.isNaN(this.targetValue)) {
            this.restart();
         }

         this.targetValue = targetValue;
      } else {
         this.finished = this.lastUpdateTime - this.duration > this.startTime;
         if (this.finished) {
            this.currentValue = targetValue;
            return this.currentValue;
         }
      }

      double easedProgress = this.easing.getFunction().apply(this.getProgress());
      if (this.currentValue > targetValue) {
         this.currentValue = this.startValue - (this.startValue - targetValue) * easedProgress;
      } else {
         this.currentValue = this.startValue + (targetValue - this.startValue) * easedProgress;
      }

      return this.currentValue;
   }

   public void restart() {
      this.startTime = System.currentTimeMillis();
      this.startValue = this.currentValue;
      this.finished = false;
   }

   public double getProgress() {
      return (double)(System.currentTimeMillis() - this.startTime) / (double)this.duration;
   }

   public Easing getEasing() {
      return this.easing;
   }

   public void setEasing(Easing easing) {
      this.easing = easing;
   }

   public long getDuration() {
      return this.duration;
   }

   public void setDuration(long durationMillis) {
      this.duration = durationMillis;
   }

   public long getLastUpdateTime() {
      return this.lastUpdateTime;
   }

   public void setLastUpdateTime(long lastUpdateTimeMillis) {
      this.lastUpdateTime = lastUpdateTimeMillis;
   }

   public long getStartTime() {
      return this.startTime;
   }

   public void setStartTime(long startTimeMillis) {
      this.startTime = startTimeMillis;
   }

   public double getStartValue() {
      return this.startValue;
   }

   public void setStartValue(double startValue) {
      this.startValue = startValue;
   }

   public double getTargetValue() {
      return this.targetValue;
   }

   public void setTargetValue(double targetValue) {
      this.targetValue = targetValue;
   }

   public double getValue() {
      return this.currentValue;
   }

   public void setCurrentValue(double currentValue) {
      this.currentValue = currentValue;
   }

   public boolean isFinished() {
      return this.finished;
   }

   public void setFinished(boolean finished) {
      this.finished = finished;
   }
}
