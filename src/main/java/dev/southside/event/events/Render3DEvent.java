package dev.southside.event.events;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import org.joml.Matrix4f;

public class Render3DEvent {
   public Camera camera;
   public PoseStack matrixStack;
   public float tickDelta;

   public Camera getCamera() {
      return this.camera;
   }

   public Matrix4f getPositionMatrix() {
      return this.matrixStack.last().pose();
   }

   public Render3DEvent(Camera camera, PoseStack matrixStack, float tickDelta) {
      this.tickDelta = tickDelta;
      this.camera = camera;
      this.matrixStack = matrixStack;
   }

   public PoseStack getMatrixStack() {
      return this.matrixStack;
   }
}
