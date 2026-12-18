package dev.southside.mixin.render;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.opengl.GlCommandEncoder;
import com.mojang.blaze3d.opengl.GlProgram;
import com.mojang.blaze3d.systems.RenderPass;
import dev.southside.utils.render.MultisampleFramebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reconciles scoped raw OpenGL drawing with Minecraft's cached GPU render passes. */
@Mixin(GlCommandEncoder.class)
public abstract class MixinGlCommandEncoder {
   @Shadow private GlProgram lastProgram;

   // A raw NanoVG/effect draw can change the driver program between GPU passes.
   // The encoder otherwise reuses a stale program while uploading the next shader's uniforms.
   @Inject(
      method = "createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalInt;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/blaze3d/systems/RenderPass;",
      at = @At("HEAD")
   )
   private void southside$refreshProgramBinding(CallbackInfoReturnable<RenderPass> callback) {
      this.lastProgram = null;
   }

   @ModifyExpressionValue(
      method = "createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalInt;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/blaze3d/systems/RenderPass;",
      at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/opengl/GlTextureView;getFbo(Lcom/mojang/blaze3d/opengl/DirectStateAccess;Lcom/mojang/blaze3d/textures/GpuTexture;)I")
   )
   private int southside$multisampleTarget(int framebuffer) {
      return MultisampleFramebuffer.redirectFramebuffer(framebuffer);
   }

   @Inject(method = "finishRenderPass", at = @At("RETURN"))
   private void southside$resumeMultisampleDraw(CallbackInfo callback) {
      MultisampleFramebuffer.restoreActiveFramebuffer();
   }
}
