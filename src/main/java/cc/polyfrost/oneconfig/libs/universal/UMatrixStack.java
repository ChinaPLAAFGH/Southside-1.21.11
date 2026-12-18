package cc.polyfrost.oneconfig.libs.universal;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.Callable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionfc;

public final class UMatrixStack {
   private final Deque<MatrixPair> stack;
   public static final UMatrixStack UNIT = new UMatrixStack();

   public UMatrixStack() {
      ArrayDeque<MatrixPair> entries = new ArrayDeque<>();
      entries.add(new MatrixPair(new Matrix4f().identity(), new Matrix3f().identity()));
      stack = entries;
   }

   private UMatrixStack(Deque<MatrixPair> entries) {
      stack = entries;
   }

   public void translate(double x, double y, double z) {
      translate((float)x, (float)y, (float)z);
   }

   public void translate(float x, float y, float z) {
      if (x != 0.0F || y != 0.0F || z != 0.0F) {
         stack.getLast().model().translate(x, y, z);
      }
   }

   public void scale(double x, double y, double z) {
      scale((float)x, (float)y, (float)z);
   }

   public void scale(float x, float y, float z) {
      if (x != 1.0F || y != 1.0F || z != 1.0F) {
         MatrixPair entry = stack.getLast();
         entry.model().scale(x, y, z);
         if (x != y || y != z) {
            float inverseX = 1.0F / x;
            float inverseY = 1.0F / y;
            float inverseZ = 1.0F / z;
            float inverseVolumeRoot = (float)Math.cbrt(inverseX * inverseY * inverseZ);
            Matrix3f normalTransform = new Matrix3f();
            normalTransform.m00 = inverseVolumeRoot * inverseX;
            normalTransform.m11 = inverseVolumeRoot * inverseY;
            normalTransform.m22 = inverseVolumeRoot * inverseZ;
            entry.normal().mul(normalTransform);
         } else if (x < 0.0F) {
            entry.normal().negateX().negateY().negateZ();
         }
      }
   }

   public void multiply(Quaternionfc quaternion) {
      stack.getLast().model().rotate(quaternion);
   }

   public UMatrixStack fork() {
      ArrayDeque<MatrixPair> entries = new ArrayDeque<>();
      entries.add(new MatrixPair(new Matrix4f().set(stack.getLast().model()), new Matrix3f().set(stack.getLast().normal())));
      return new UMatrixStack(entries);
   }

   public void push() {
      stack.addLast(new MatrixPair(new Matrix4f().set(stack.getLast().model()), new Matrix3f().set(stack.getLast().normal())));
   }

   public void pop() {
      stack.removeLast();
   }

   public MatrixPair peek() {
      return stack.getLast();
   }

   public boolean isEmpty() {
      return stack.size() == 1;
   }

   public void applyToGlobalState() {
      RenderSystem.getModelViewStack().mul(stack.getLast().model());
   }

   public <T> T runWithGlobalState(Callable<T> action) {
      UGraphics.GL.pushMatrix();
      applyToGlobalState();
      T result = null;
      try {
         result = action.call();
      } catch (Exception exception) {
         exception.printStackTrace();
      }
      UGraphics.GL.popMatrix();
      return result;
   }

   public static final class Compat {
      public static final Compat INSTANCE = new Compat();
      private static final List<UMatrixStack> stack = new ArrayList<>();

      public UMatrixStack get() {
         return stack.isEmpty() ? new UMatrixStack() : stack.get(stack.size() - 1);
      }

      public <T> T runLegacyMethod(UMatrixStack matrices, Callable<T> action) {
         stack.add(matrices);
         T result = null;
         try {
            result = action.call();
         } catch (Exception exception) {
            exception.printStackTrace();
         }
         stack.remove(stack.size() - 1);
         return result;
      }
   }
}
