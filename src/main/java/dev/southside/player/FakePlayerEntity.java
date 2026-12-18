package dev.southside.player;

import com.mojang.authlib.GameProfile;
import dev.southside.utils.MinecraftInstance;
import java.util.UUID;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.player.Player;

public class FakePlayerEntity extends RemotePlayer {
   public boolean spawned;
   public boolean targeted;

   public FakePlayerEntity(Player sourcePlayer, String name, float health, boolean copyInventory) {
      super(MinecraftInstance.client.level, new GameProfile(UUID.randomUUID(), name));
      this.copyPosition(sourcePlayer);
      this.yRotO = this.getYRot();
      this.xRotO = this.getXRot();
      this.yHeadRot = sourcePlayer.yHeadRot;
      this.yHeadRotO = this.yHeadRot;
      this.yBodyRot = sourcePlayer.yBodyRot;
      this.yBodyRotO = this.yBodyRot;
      Byte modelParts = sourcePlayer.getEntityData().get(Player.DATA_PLAYER_MODE_CUSTOMISATION);
      this.entityData.set(Player.DATA_PLAYER_MODE_CUSTOMISATION, modelParts);
      this.getAttributes().assignAllValues(sourcePlayer.getAttributes());
      this.setPose(sourcePlayer.getPose());
      var cloak = (dev.southside.mixin.accessors.ClientAvatarStateAccessor) this.avatarState();
      cloak.southside$setXCloak(this.getX());
      cloak.southside$setYCloak(this.getY());
      cloak.southside$setZCloak(this.getZ());
      cloak.southside$setXCloakO(this.getX());
      cloak.southside$setYCloakO(this.getY());
      cloak.southside$setZCloakO(this.getZ());
      if (health <= 20.0F) {
         this.setHealth(health);
      } else {
         this.setHealth(health);
         this.setAbsorptionAmount(health - 20.0F);
      }

      if (copyInventory) {
         this.getInventory().replaceWith(sourcePlayer.getInventory());
      }
   }

   public void spawn() {
      if (MinecraftInstance.client.level != null) {
         this.unsetRemoved();
         MinecraftInstance.client.level.addEntity(this);
      }
   }

   public void despawn() {
      if (MinecraftInstance.client.level != null) {
         MinecraftInstance.client.level.removeEntity(this.getId(), RemovalReason.DISCARDED);
         this.setRemoved(RemovalReason.DISCARDED);
      }
   }
}
