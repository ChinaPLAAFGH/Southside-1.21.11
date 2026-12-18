package dev.southside.mixin.misc;

import dev.southside.Southside;
import dev.southside.event.events.ChestOpenEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ChestBlockEntity.class})
public class MixinChestBlockEntity {
   @Inject(
      method = {"Lnet/minecraft/world/level/block/entity/ChestBlockEntity;startOpen(Lnet/minecraft/world/entity/ContainerUser;)V"},
      at = {@At("HEAD")}
   )
   public void onOnOpenHead(net.minecraft.world.entity.ContainerUser user, CallbackInfo callbackInfo) {
      if (!(user.getLivingEntity() instanceof Player playerEntity)) return;
      Southside.INSTANCE.getEventBus().dispatch(new ChestOpenEvent(playerEntity, ((ChestBlockEntity)(Object)this).getBlockPos()));
   }
}
