package dev.southside.mixin;

import dev.southside.Southside;
import dev.southside.event.events.AddEntityEvent;
import dev.southside.event.events.RemoveEntityEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Entity.RemovalReason;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientLevel.class})
public class MixinClientWorld {
   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/ClientLevel;removeEntity(ILnet/minecraft/world/entity/Entity$RemovalReason;)V"},
      at = {@At("HEAD")}
   )
   private void onRemoveEntityHead(int entityId, RemovalReason removalReason, CallbackInfo callbackInfo) {
      ClientLevel clientWorld = (ClientLevel)(Object)this;
      Entity entityById = clientWorld.getEntity(entityId);
      Southside.INSTANCE.getEventBus().post(new RemoveEntityEvent(entityById, removalReason, clientWorld));
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/ClientLevel;addEntity(Lnet/minecraft/world/entity/Entity;)V"},
      at = {@At("RETURN")}
   )
   private void onAddEntityReturn(Entity entity, CallbackInfo callbackInfo) {
      Southside.INSTANCE.getEventBus().post(new AddEntityEvent(entity, (ClientLevel)(Object)this));
   }
}
