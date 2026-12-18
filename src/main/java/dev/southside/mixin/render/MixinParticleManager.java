package dev.southside.mixin.render;

import dev.southside.Southside;
import dev.southside.module.impl.render.NoRender;
import net.minecraft.client.particle.FireworkParticles.OverlayParticle;
import net.minecraft.client.particle.FireworkParticles.Starter;
import net.minecraft.client.particle.HugeExplosionParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.TerrainParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ParticleEngine.class})
public class MixinParticleManager {
   @Inject(
      at = {@At("HEAD")},
      method = {"Lnet/minecraft/client/particle/ParticleEngine;add(Lnet/minecraft/client/particle/Particle;)V"},
      cancellable = true
   )
   public void onAddParticleHead(Particle particle, CallbackInfo callbackInfo) {
      NoRender noRender = Southside.INSTANCE.getModuleManager().getModuleByClass(NoRender.class);
      if (noRender.isEnabled()) {
         if (noRender.explosions.getValue() && particle instanceof HugeExplosionParticle) {
            callbackInfo.cancel();
         }

         if (noRender.breakParticles.getValue() && particle instanceof TerrainParticle) {
            callbackInfo.cancel();
         }

         if (noRender.flowerRocket.getValue() && (particle instanceof Starter || particle instanceof OverlayParticle)) {
            callbackInfo.cancel();
         }
      }
   }
}
