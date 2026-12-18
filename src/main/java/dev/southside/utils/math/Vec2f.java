package dev.southside.utils.math;

import java.nio.FloatBuffer;

public class Vec2f {
   public float x;
   public float y;

   public Vec2f scale(float factor) {
      float scaledX = this.x * factor;
      float scaledY = this.y * factor;
      return new Vec2f(scaledX, scaledY);
   }

   public Vec2f negate() {
      return this.scale(-1.0F);
   }

   public float length() {
      return (float)Math.sqrt(this.lengthSquared());
   }

   public float dot(Vec2f other) {
      return this.x * other.x + this.y * other.y;
   }

   public Vec2f subtract(Vec2f other) {
      return this.add(other.negate());
   }

   public float lengthSquared() {
      return this.x * this.x + this.y * this.y;
   }

   public Vec2f lerp(Vec2f target, float amount) {
      return this.scale(1.0F - amount).add(target.scale(amount));
   }

   public void writeToFloatBuffer(FloatBuffer buffer) {
      buffer.put(this.x).put(this.y);
      buffer.flip();
   }

   public float getY() {
      return this.y;
   }

   public Vec2f add(Vec2f other) {
      float sumX = this.x + other.x;
      float sumY = this.y + other.y;
      return new Vec2f(sumX, sumY);
   }

   public Vec2f normalize() {
      float magnitude = this.length();
      return this.divide(magnitude);
   }

   public Vec2f() {
      this.x = 0.0F;
      this.y = 0.0F;
   }

   public Vec2f divide(float divisor) {
      return this.scale(1.0F / divisor);
   }

   public Vec2f(float x, float y) {
      this.x = x;
      this.y = y;
   }

   public float getX() {
      return this.x;
   }

}
