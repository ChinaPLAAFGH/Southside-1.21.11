package dev.southside.mixin.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import cc.polyfrost.oneconfig.events.event.RenderEvent;
import dev.southside.Southside;
import dev.southside.event.Stage;
import dev.southside.event.events.Render2DEvent;
import dev.southside.event.events.Render3DEvent;
import dev.southside.event.events.RenderWorldOverlayEvent;
import dev.southside.module.impl.render.MotionBlur;
import dev.southside.module.impl.render.NoRender;
import dev.southside.module.impl.render.RainLove;
import dev.southside.utils.types.Rotation;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import dev.southside.utils.raytrace.RayCastUtils;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.render.WorldRenderBatch;
import dev.southside.utils.render.WorldToScreen;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {GameRenderer.class},
   priority = 4514
)
public abstract class MixinGameRenderer {
   @Shadow
   @Final
   Minecraft minecraft;
   @Shadow
   private long lastActiveTime;
   @Shadow
   private boolean effectActive;
   @Shadow
   @Final
   private RenderBuffers renderBuffers;
   @Shadow
   @Final
   private Camera mainCamera;

   @Inject(method = "render", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V",
      shift = Shift.AFTER))
   private void blurWorld(DeltaTracker tickCounter, boolean renderWorld, CallbackInfo ci) {
      Southside southside = Southside.INSTANCE;
      if (southside != null && southside.getModuleManager() != null) {
         southside.getModuleManager().getModuleByClass(MotionBlur.class).render();
      }
   }

   @Inject(method = {"resetData", "close"}, at = @At("HEAD"))
   private void releaseMotionBlur(CallbackInfo ci) {
      Southside southside = Southside.INSTANCE;
      if (southside != null && southside.getModuleManager() != null) {
         southside.getModuleManager().getModuleByClass(MotionBlur.class).release();
      }
   }

   @Shadow
   protected abstract void bobHurt(PoseStack matrices, float tickDelta);

   @Redirect(
      method = {"Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/util/Mth;lerp(FFF)F"
      )
   )
   private float suppressNauseaInterpolation(float delta, float start, float end) {
      NoRender noRender = Southside.INSTANCE.getModuleManager().getModuleByClass(NoRender.class);
      return noRender.isEnabled() && noRender.nausea.getValue() ? 0.0F : Mth.lerp(delta, start, end);
   }

   @Redirect(
      method = {"Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"
      )
   )
   private void captureWorldRenderMatrix(
      LevelRenderer worldRenderer, GraphicsResourceAllocator allocator, DeltaTracker tickCounter,
      boolean renderFlag, Camera mainCamera, Matrix4f worldMatrix, Matrix4f projectionMatrix,
      Matrix4f cullingProjection, com.mojang.blaze3d.buffers.GpuBufferSlice fog, org.joml.Vector4f fogColor, boolean renderSky
   ) {
      WorldToScreen.updateMatrices(worldMatrix, RenderSystem.getModelViewMatrix(), projectionMatrix);
      RainLove rainLove = Southside.INSTANCE.getModuleManager().getModuleByClass(RainLove.class);
      rainLove.setRenderingWorld(true);
      try {
         worldRenderer.renderLevel(allocator, tickCounter, renderFlag, mainCamera, worldMatrix, projectionMatrix, cullingProjection, fog, fogColor, renderSky);
      } finally {
         rainLove.setRenderingWorld(false);
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V"},
      at = {@At(
         value = "INVOKE_STRING",
         target = "Lnet/minecraft/util/profiling/ProfilerFiller;popPush(Ljava/lang/String;)V",
         args = {"ldc=hand"}
      )}
   )
   private void renderWorldOverlays(DeltaTracker tickCounter, CallbackInfo callbackInfo) {
      PoseStack matrices = new PoseStack();
      WorldRenderBatch.renderFrame(matrices, () -> Southside.INSTANCE.getEventBus().post(
         new Render3DEvent(this.mainCamera, matrices, tickCounter.getGameTimeDeltaPartialTick(false))));
   }

   @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "render",
      at = @At(value = "NEW", target = "net/minecraft/client/gui/GuiGraphics"))
   private GuiGraphics southside$beginGuiExtraction(GuiGraphics graphics) {
      return dev.southside.utils.render.NanoVgGuiLayers.begin(graphics);
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void southside$closeGuiLayers(CallbackInfo ci) { dev.southside.utils.render.NanoVgGuiLayers.close(); }

   // Keep the original world-only Render2DEvent after vanilla HUD and before screens.
   // Projected world markers use an earlier pass so HUD content always stays above them.
   @WrapOperation(method = "render", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/gui/Gui;render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"),
      require = 1, allow = 1)
   private void renderScreenOverlays(Gui hud, GuiGraphics graphics, DeltaTracker tickCounter, Operation<Void> original) {
      Southside.INSTANCE.getEventBus().post(new RenderWorldOverlayEvent(graphics, tickCounter.getGameTimeDeltaPartialTick(false)));
      graphics.nextStratum();
      original.call(hud, graphics, tickCounter);
      graphics.nextStratum();
      Southside.INSTANCE.getEventBus().post(new Render2DEvent(graphics, tickCounter.getGameTimeDeltaPartialTick(false)));
      graphics.nextStratum();
   }

   @Inject(method = "render", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"))
   private void southside$finishGuiExtraction(DeltaTracker tickCounter, boolean renderFlag, CallbackInfo ci) {
      try {
         // Global overlays (notifications and ClickGUI fade-out) belong above screens,
         // but must be captured before GuiRenderer submits and resets this frame's GUI.
         Southside.INSTANCE.getEventBus().post(new RenderEvent(Stage.POST, tickCounter.getGameTimeDeltaPartialTick(false)));
      } finally {
         dev.southside.utils.render.NanoVgGuiLayers.end();
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/renderer/GameRenderer;bobHurt(Lcom/mojang/blaze3d/vertex/PoseStack;F)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onTiltViewWhenHurtHead(PoseStack matrices, float tickDelta, CallbackInfo callbackInfo) {
      NoRender noRender = Southside.INSTANCE.getModuleManager().getModuleByClass(NoRender.class);
      if (noRender.isEnabled() && noRender.hurtCam.getValue()) {
         callbackInfo.cancel();
      }
   }

   @Shadow
   protected abstract void bobView(PoseStack matrices, float tickDelta);

   @Shadow
   public abstract void tick();
}
