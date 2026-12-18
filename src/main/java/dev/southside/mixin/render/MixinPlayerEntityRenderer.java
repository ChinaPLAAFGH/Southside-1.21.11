package dev.southside.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.Southside;
import dev.southside.module.impl.render.RainLove;
import dev.southside.render.DragonWingsFeatureRenderer;
import dev.southside.world.MenuIslandVisitor;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({AvatarRenderer.class})
public class MixinPlayerEntityRenderer {
   @Inject(method = "scale(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
      at = @At("RETURN"))
   private void animatePlayerScale(AvatarRenderState state, PoseStack matrices, CallbackInfo callbackInfo) {
      Southside southside = Southside.INSTANCE;
      if (southside != null && southside.getModuleManager() != null) {
         RainLove rainLove = southside.getModuleManager().getModuleByClass(RainLove.class);
         if (rainLove.isEnabled()) {
            rainLove.apply(state, matrices);
         }
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/renderer/entity/player/AvatarRenderer;<init>(Lnet/minecraft/client/renderer/entity/EntityRendererProvider$Context;Z)V"},
      at = {@At("RETURN")}
   )
   private void onInitReturn(Context context, boolean slim, CallbackInfo callbackInfo) {
      AvatarRenderer playerEntityRenderer = (AvatarRenderer)(Object)this;
      playerEntityRenderer.addLayer(new DragonWingsFeatureRenderer((RenderLayerParent<AvatarRenderState, PlayerModel>)(Object)this));
   }

   /** The menu figure has no floating name, so the seated visitor must not draw one either. */
   @Inject(
      method = {"Lnet/minecraft/client/renderer/entity/player/AvatarRenderer;submitNameTag(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onRenderLabel(AvatarRenderState state, PoseStack matrices,
                              net.minecraft.client.renderer.SubmitNodeCollector collector, net.minecraft.client.renderer.state.CameraRenderState camera, CallbackInfo callbackInfo) {
      if (MenuIslandVisitor.isSeated(state.id)) {
         callbackInfo.cancel();
      }
   }
}
