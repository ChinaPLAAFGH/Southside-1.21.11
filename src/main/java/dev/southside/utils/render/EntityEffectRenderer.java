package dev.southside.utils.render;

import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import com.mojang.math.Axis;
import dev.southside.module.impl.client.Theme;
import dev.southside.utils.TimerUtil;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

public class EntityEffectRenderer {
   public static Minecraft minecraftClient = Minecraft.getInstance();
   public static float previousPhase;
   public static float phase;
   public static TimerUtil timer = new TimerUtil();
   public static float rotation = 1.0F;
   public static float previousRotation;
   public static float rotationSpeed = 1.0F;
   public static boolean rotationFalling;

   static {
      timer.reset();
   }

   public static void flushBuffer(BufferBuilder buffer) {
      MeshData builtBuffer = buffer.build();
      if (builtBuffer != null) {
         ImmediateMeshRenderer.draw(builtBuffer, null, false, false);
      }
   }

   public static double wave(double angle) {
      return Math.abs(1.0 + Math.sin(angle)) / 2.0;
   }

   public static float getTickDelta() {
      return minecraftClient.getDeltaTracker().getGameTimeDeltaPartialTick(false);
   }

   public static double lerp(double start, double end, double delta) {
      return start + (end - start) * delta;
   }

   public static float lerp(float start, float end, double delta) {
      return (float)lerp((double)start, (double)end, (double)(float)delta);
   }

   public static Color withAlpha(Color color, int alpha) {
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), Mth.clamp(alpha, 0, 255));
   }

   public static Color withAlphaScaled(Color color, float opacity) {
      opacity = Math.min(1.0F, Math.max(0.0F, opacity));
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), (int)(color.getAlpha() * opacity));
   }

   public static void renderFireflySwirl(int trailLength, int rotationMultiplier, float heightDivisor, float waveFrequency, Entity entity) {
      Camera camera = minecraftClient.gameRenderer.getMainCamera();
      double x = lerp(entity.xo, entity.getX(), getTickDelta()) - camera.position().x;
      double y = lerp(entity.yo, entity.getY(), getTickDelta()) - camera.position().y;
      double z = lerp(entity.zo, entity.getZ(), getTickDelta()) - camera.position().z;
      float age = (float)lerp((double)(entity.tickCount - 1), (double)entity.tickCount, getTickDelta());


      Identifier texture = Identifier.fromNamespaceAndPath("southside", "hud/firefly.png");

      BufferBuilder buffer = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
      boolean visible = minecraftClient.player.hasLineOfSight(entity);

      for (int arm = 0; arm < 3; arm++) {
         for (int point = 0; point <= trailLength; point++) {
            double angle = Math.toRadians(((point / 1.5F + age) * rotationMultiplier + arm * 120) % (float)(rotationMultiplier * 360));
            double heightOffset = Math.sin(Math.toRadians(age * 2.5F + point * (arm + 1)) * waveFrequency) / heightDivisor;
            float progress = (float)point / (float)trailLength;
            PoseStack matrices = new PoseStack();
            matrices.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
            matrices.mulPose(Axis.YP.rotationDegrees(camera.yRot() + 180.0F));
            matrices.translate(x + Math.cos(angle) * entity.getBbWidth(), y + 1.0 + heightOffset, z + Math.sin(angle) * entity.getBbWidth());
            matrices.mulPose(Axis.YP.rotationDegrees(-camera.yRot()));
            matrices.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
            Matrix4f matrix = matrices.last().pose();
            int colorOffset = (int)(180.0F * progress);
            int color = withAlphaScaled(Theme.getColor(colorOffset), progress).getRGB();
            float radius = Math.max(0.24F * progress, 0.2F);
            buffer.addVertex(matrix, -radius, radius, 0.0F).setUv(0.0F, 1.0F).setColor(color);
            buffer.addVertex(matrix, radius, radius, 0.0F).setUv(1.0F, 1.0F).setColor(color);
            buffer.addVertex(matrix, radius, -radius, 0.0F).setUv(1.0F, 0.0F).setColor(color);
            buffer.addVertex(matrix, -radius, -radius, 0.0F).setUv(0.0F, 0.0F).setColor(color);
         }
      }

      ImmediateMeshRenderer.draw(buffer.buildOrThrow(), texture, visible, true);

   }

   public static void renderCaptureMarker(Entity entity) {
      Camera camera = minecraftClient.gameRenderer.getMainCamera();
      double x = lerp(entity.xo, entity.getX(), getTickDelta()) - camera.position().x;
      double y = lerp(entity.yo, entity.getY(), getTickDelta()) - camera.position().y;
      double z = lerp(entity.zo, entity.getZ(), getTickDelta()) - camera.position().z;
      PoseStack matrices = new PoseStack();


      matrices.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
      matrices.mulPose(Axis.YP.rotationDegrees(camera.yRot() + 180.0F));
      matrices.translate(x, y + entity.getEyeHeight(entity.getPose()) / 2.0F, z);
      matrices.mulPose(Axis.YP.rotationDegrees(-camera.yRot()));
      matrices.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
      matrices.mulPose(Axis.ZP.rotationDegrees(lerp(previousRotation, rotation, getTickDelta())));


      Identifier texture = Identifier.fromNamespaceAndPath("southside", "hud/capture.png");
      matrices.translate(-0.75, -0.75, -0.01);
      Matrix4f matrix = matrices.last().pose();

      BufferBuilder buffer = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
      buffer.addVertex(matrix, 0.0F, 1.5F, 0.0F).setUv(0.0F, 1.0F).setColor(Theme.getColor(90).getRGB());
      buffer.addVertex(matrix, 1.5F, 1.5F, 0.0F).setUv(1.0F, 1.0F).setColor(Theme.getColor(0).getRGB());
      buffer.addVertex(matrix, 1.5F, 0.0F, 0.0F).setUv(1.0F, 0.0F).setColor(Theme.getColor(180).getRGB());
      buffer.addVertex(matrix, 0.0F, 0.0F, 0.0F).setUv(0.0F, 0.0F).setColor(Theme.getColor(270).getRGB());
      ImmediateMeshRenderer.draw(buffer.buildOrThrow(), texture, false, true);





   }

   public static void renderCaptureRing(PoseStack matrices, Entity entity) {
      double interpolatedPhase = previousPhase + (phase - previousPhase) * getTickDelta();
      double trailingWave = wave(interpolatedPhase - 0.45F);
      double leadingWave = wave(interpolatedPhase);
      double x = entity.xo + (entity.getX() - entity.xo) * getTickDelta() - minecraftClient.getEntityRenderDispatcher().camera.position().x();
      double trailingY = entity.yo
         + (entity.getY() - entity.yo) * getTickDelta()
         - minecraftClient.getEntityRenderDispatcher().camera.position().y()
         + trailingWave * entity.getBbHeight();
      double z = entity.zo + (entity.getZ() - entity.zo) * getTickDelta() - minecraftClient.getEntityRenderDispatcher().camera.position().z();
      double leadingY = entity.yo
         + (entity.getY() - entity.yo) * getTickDelta()
         - minecraftClient.getEntityRenderDispatcher().camera.position().y()
         + leadingWave * entity.getBbHeight();
      matrices.pushPose();




      BufferBuilder buffer = Tesselator.getInstance().begin(Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);

      for (int point = 0; point <= 30; point++) {
         float ringX = (float)(x + Math.cos(point * 6.28 / 30.0) * entity.getBbWidth() * 0.8);
         float ringZ = (float)(z + Math.sin(point * 6.28 / 30.0) * entity.getBbWidth() * 0.8);
         buffer.addVertex(matrices.last().pose(), ringX, (float)leadingY, ringZ)
            .setColor(withAlpha(Theme.getColor(point), 170).getRGB());
         buffer.addVertex(matrices.last().pose(), ringX, (float)trailingY, ringZ)
            .setColor(withAlpha(Theme.getColor(point), 0).getRGB());
      }

      flushBuffer(buffer);


      matrices.popPose();
   }

   public static void renderAuraTendrils(PoseStack matrices, @NotNull Entity entity) {
      List<Vec3> first = new ArrayList<>();
      List<Vec3> second = new ArrayList<>();
      List<Vec3> third = new ArrayList<>();
      double x = entity.xo + (entity.getX() - entity.xo) * getTickDelta() - minecraftClient.getEntityRenderDispatcher().camera.position().x();
      double y = entity.yo + (entity.getY() - entity.yo) * getTickDelta() - minecraftClient.getEntityRenderDispatcher().camera.position().y();
      double z = entity.zo + (entity.getZ() - entity.zo) * getTickDelta() - minecraftClient.getEntityRenderDispatcher().camera.position().z();
      double height = entity.getBbHeight();

      for (int point = 0; point <= 361; point++) {
         double firstSin = Math.sin(Math.toRadians(point));
         double firstCos = Math.cos(Math.toRadians(point));
         first.add(new Vec3((float)(firstCos * 0.5), height, (float)(firstSin * 0.5)));
         double secondSin = Math.sin(Math.toRadians((point + 120) % 360));
         double secondCos = Math.cos(Math.toRadians(point + 120) % 360.0);
         second.add(new Vec3((float)(secondCos * 0.5), height, (float)(secondSin * 0.5)));
         double thirdSin = Math.sin(Math.toRadians((point + 240) % 360));
         double thirdCos = Math.cos(Math.toRadians((point + 240) % 360));
         third.add(new Vec3((float)(thirdCos * 0.5), height, (float)(thirdSin * 0.5)));
         height -= 0.004F;
      }

      matrices.pushPose();
      matrices.translate(x, y, z);




      Matrix4f matrix = matrices.last().pose();
      BufferBuilder buffer = Tesselator.getInstance().begin(Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
      drawTendril(buffer, matrix, first);

      buffer = Tesselator.getInstance().begin(Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
      drawTendril(buffer, matrix, second);

      buffer = Tesselator.getInstance().begin(Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
      drawTendril(buffer, matrix, third);

      matrices.translate(-x, -y, -z);


      matrices.popPose();
   }

   private static void drawTendril(BufferBuilder buffer, Matrix4f matrix, List<Vec3> points) {
      for (int point = 0; point < points.size() - 1; point++) {
         float opacity = 1.0F - ((float)point + (float)timer.getElapsedMillis() / 5.0F) % 360.0F / 60.0F;
         Vec3 current = points.get(point);
         buffer.addVertex(matrix, (float)current.x, (float)current.y, (float)current.z)
            .setColor(withAlpha(Theme.getColor((int)((float)point / 20.0F)), (int)(opacity * 255.0F)).getRGB());
         Vec3 next = points.get(point + 1);
         buffer.addVertex(matrix, (float)next.x, (float)next.y + 0.1F, (float)next.z)
            .setColor(withAlpha(Theme.getColor((int)((float)point / 20.0F)), (int)(opacity * 255.0F)).getRGB());
      }
      flushBuffer(buffer);
   }

   public static void updateAnimation() {
      previousPhase = phase;
      phase += 0.15F;
      previousRotation = rotation;
      rotation += rotationSpeed;
      if (rotationSpeed > 25.0F) {
         rotationFalling = true;
      }
      if (rotationSpeed < -25.0F) {
         rotationFalling = false;
      }
      rotationSpeed = rotationFalling ? rotationSpeed - 0.5F : rotationSpeed + 0.5F;
   }
}
