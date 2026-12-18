package dev.southside.mixin.render;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.southside.module.impl.render.BrokenClouds;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.server.level.ParticleStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({LevelRenderer.class})
public class MixinWorldRenderer {
   @Final
   @Shadow
   private Minecraft minecraft;
   @Shadow
   private ClientLevel level;
   @Final
   @Shadow
   private CloudRenderer cloudRenderer;
   @Unique
   private boolean southside$brokenClouds;

   @ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/Options;getCloudsType()Lnet/minecraft/client/CloudStatus;"))
   private CloudStatus applyBrokenCloudMode(CloudStatus mode) {
      boolean broken = BrokenClouds.shouldRender();
      if (this.southside$brokenClouds != broken) {
         this.southside$brokenClouds = broken;
         this.cloudRenderer.markForRebuild();
      }
      return broken ? CloudStatus.FAST : mode;
   }

   @Unique private net.minecraft.client.renderer.culling.Frustum southside$cullingFrustum;
   @org.spongepowered.asm.mixin.injection.Inject(method = "cullTerrain", at = @At("HEAD"))
   private void southside$captureFrustum(net.minecraft.client.Camera camera,
      net.minecraft.client.renderer.culling.Frustum frustum, boolean spectator,
      org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) { southside$cullingFrustum = frustum; }
}
