package dev.southside.mixin.block;

import dev.southside.Southside;
import dev.southside.event.events.EntityCollisionEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({WebBlock.class})
public class MixinCobwebBlock {
   @Inject(
      method = {"Lnet/minecraft/world/level/block/WebBlock;entityInside(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/InsideBlockEffectApplier;Z)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   public void onOnEntityCollisionHead(BlockState blockState, Level world, BlockPos blockPos, Entity entity, net.minecraft.world.entity.InsideBlockEffectApplier effects, boolean inside, CallbackInfo callbackInfo) {
      EntityCollisionEvent entityCollisionEvent = new EntityCollisionEvent(blockState, world, blockPos, entity);
      Southside.INSTANCE.getEventBus().postCancellableEvent(entityCollisionEvent);
      if (entityCollisionEvent.isCancelled()) {
         callbackInfo.cancel();
      }
   }
}
