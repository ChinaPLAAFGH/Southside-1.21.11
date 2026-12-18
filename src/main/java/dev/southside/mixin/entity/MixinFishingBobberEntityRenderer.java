package dev.southside.mixin.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.Southside;
import dev.southside.module.impl.render.NoRender;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.client.renderer.entity.state.FishingHookRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({FishingHookRenderer.class})
public class MixinFishingBobberEntityRenderer {
   @Inject(
      method = {"Lnet/minecraft/client/renderer/entity/FishingHookRenderer;submit(Lnet/minecraft/client/renderer/entity/state/FishingHookRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onRenderHead(FishingHookRenderState state, PoseStack matrices, net.minecraft.client.renderer.SubmitNodeCollector collector, net.minecraft.client.renderer.state.CameraRenderState camera, CallbackInfo callbackInfo) {
      NoRender noRender = Southside.INSTANCE.getModuleManager().getModuleByClass(NoRender.class);
      if (noRender.fishingHook.getValue()) {
         callbackInfo.cancel();
      }
   }
}
