package dev.southside.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.Southside;
import dev.southside.event.events.ItemTransformEvent;
import net.minecraft.client.renderer.block.model.ItemTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ItemTransform.class})
public abstract class MixinTransformation {
   @Inject(
      method = {"Lnet/minecraft/client/renderer/block/model/ItemTransform;apply(ZLcom/mojang/blaze3d/vertex/PoseStack$Pose;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onApplyHead(boolean leftHanded, PoseStack.Pose matrixStack, CallbackInfo callbackInfo) {
      ItemTransformEvent itemTransformEvent = (ItemTransformEvent)Southside.INSTANCE
         .getEventBus()
         .postCancellableEvent(ItemTransformEvent.getInstance((ItemTransform)(Object)this, leftHanded, matrixStack));
      if (itemTransformEvent.isCancelled()) {
         callbackInfo.cancel();
      }
   }
}
