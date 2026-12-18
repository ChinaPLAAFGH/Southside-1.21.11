package dev.southside.utils.math;

public record AngleAdjustment(double adjustedYaw, int deltaDegrees, double errorDegrees) {

   public int delta() {
      return this.deltaDegrees;
   }

   @Override
   public String toString() {
      return String.format("adjusted=%.2f°, delta=%d°, error=%.2f°", this.adjustedYaw, this.deltaDegrees, this.errorDegrees);
   }

   public double error() {
      return this.errorDegrees;
   }

   public double adjusted() {
      return this.adjustedYaw;
   }
}
