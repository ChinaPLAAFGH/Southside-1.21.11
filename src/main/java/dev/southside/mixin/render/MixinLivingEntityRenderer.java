package dev.southside.mixin.render;

import dev.southside.utils.MinecraftInstance;
import dev.southside.utils.rotation.RotationUtils;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LivingEntityRenderer.class})
public abstract class MixinLivingEntityRenderer<T extends LivingEntity, S extends LivingEntityRenderState, M extends EntityModel<? super S>>
   extends EntityRenderer<T, S> {
   protected MixinLivingEntityRenderer(Context context) {
      super(context);
   }

   @Inject(
      method = {"Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V"},
      at = {@At("TAIL")}
   )
   private void onUpdateRenderStateTail(T entity, S renderState, float tickDelta, CallbackInfo callbackInfo) {
      boolean isLocalPlayer = MinecraftInstance.client.player != null && entity == MinecraftInstance.client.player;

      if (isLocalPlayer) {
         RotationUtils.applyBodyYawToRenderState((AvatarRenderState)renderState, tickDelta);
         RotationUtils.applyYawToRenderState((AvatarRenderState)renderState, tickDelta);
         RotationUtils.applyPitchToRenderState((AvatarRenderState)renderState, tickDelta);
      }
   }
}
