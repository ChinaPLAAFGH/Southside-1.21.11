package dev.southside.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.Southside;
import dev.southside.event.events.ItemEntityRenderEvent;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ItemEntityRenderer.class})
public abstract class MixinItemEntityRenderer {
   @Inject(
      method = {"Lnet/minecraft/client/renderer/entity/ItemEntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onRenderHead(ItemEntityRenderState state, PoseStack matrices, SubmitNodeCollector vertexConsumers, net.minecraft.client.renderer.state.CameraRenderState camera, CallbackInfo callbackInfo) {
      ItemEntityRenderEvent event = (ItemEntityRenderEvent) Southside.INSTANCE.getEventBus()
         .postCancellableEvent(ItemEntityRenderEvent.prepare(state, matrices, vertexConsumers, state.lightCoords));
      if (event.isCancelled()) {
         callbackInfo.cancel();
      }
   }
}
