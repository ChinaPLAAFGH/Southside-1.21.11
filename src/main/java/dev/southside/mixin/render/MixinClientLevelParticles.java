package dev.southside.mixin.render;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.level.ParticleStatus;
import org.spongepowered.asm.mixin.*;
@Mixin(ClientLevel.class)
public class MixinClientLevelParticles {
    @Shadow @Final private Minecraft minecraft;
   /**
    * @author Southside
    * @reason Null-safe particle mode lookup.
    */
   @Overwrite
   private ParticleStatus calculateParticleLevel(boolean canSpawnOnMinimal) {
      if (this.minecraft == null) {
         return ParticleStatus.MINIMAL;
      }

      ParticleStatus particlesMode = this.minecraft.options.particles().get();
      if (canSpawnOnMinimal && particlesMode == ParticleStatus.MINIMAL && ((ClientLevel)(Object)this).random.nextInt(10) == 0) {
         particlesMode = ParticleStatus.DECREASED;
      }

      if (particlesMode == ParticleStatus.DECREASED && ((ClientLevel)(Object)this).random.nextInt(3) == 0) {
         particlesMode = ParticleStatus.MINIMAL;
      }

      return particlesMode;
   }
}
