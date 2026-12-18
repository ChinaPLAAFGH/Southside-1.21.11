package dev.southside.mixin.network;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.southside.Southside;
import dev.southside.netease.skin.NelSkins;
import dev.southside.event.events.ServerSessionResetEvent;
import dev.southside.event.events.GameJoinPostEvent;
import dev.southside.event.events.GameJoinPreEvent;
import dev.southside.event.events.SendChatMessageEvent;
import dev.southside.module.impl.misc.ChatBypass;
import dev.southside.module.impl.misc.Disabler;
import dev.southside.module.impl.movement.TP2Bed;
import dev.southside.utils.ChatUtils;
import dev.southside.utils.MinecraftInstance;
import dev.southside.utils.types.Rotation;
import dev.southside.event.events.UnknownCustomPayloadEvent;
import dev.southside.manager.ServerPacketManager;
import dev.southside.manager.GameplayState;
import dev.southside.manager.ServerIdentityManager;
import dev.southside.mixininterfaces.PositionAccess;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.player.MovementUtils;
import java.util.Set;
import java.util.concurrent.LinkedBlockingQueue;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.world.level.GameType;
import net.minecraft.network.protocol.game.ClientboundStartConfigurationPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ClientPacketListener.class})
public class MixinClientPlayNetworkHandler {
   @Unique
   private float savedClientYaw;
   @Unique
   private float savedClientPitch;
   @Unique
   private boolean restoreClientRotation;
   @Shadow
   private ClientLevel level;
   @Unique
   private boolean worldAlreadyLoaded;

   @Inject(method = "handlePlayerInfoUpdate", at = @At("TAIL"))
   private void onNelPlayerList(ClientboundPlayerInfoUpdatePacket packet, CallbackInfo callbackInfo) {
      NelSkins.onPlayerList((ClientPacketListener)(Object)this, packet);
      ServerIdentityManager.INSTANCE.onPlayerInfo((ClientPacketListener)(Object)this, packet);
   }

   @Inject(method = "handlePlayerInfoRemove", at = @At("TAIL"))
   private void onIdentityPlayerRemoved(ClientboundPlayerInfoRemovePacket packet, CallbackInfo callbackInfo) {
      ServerIdentityManager.INSTANCE.onPlayerRemoved((ClientPacketListener)(Object)this, packet);
   }

   @Inject(method = "handlePlayerAbilities", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
      shift = Shift.AFTER))
   private void onTp2BedAbilities(ClientboundPlayerAbilitiesPacket packet, CallbackInfo callbackInfo) {
      TP2Bed.onServerAbilities((ClientPacketListener)(Object)this, packet.isFlying());
   }

   @Inject(method = "handleGameEvent", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
      shift = Shift.AFTER))
   private void onTp2BedGameMode(ClientboundGameEventPacket packet, CallbackInfo callbackInfo) {
      TP2Bed.onServerGameMode((ClientPacketListener)(Object)this, packet);
   }

   @Inject(method = "handleRespawn", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
      shift = Shift.AFTER))
   private void onTp2BedRespawn(ClientboundRespawnPacket packet, CallbackInfo callbackInfo) {
      GameplayState.stopActions();
      GameplayState.resetSession();
      TP2Bed.beforeServerRespawn((ClientPacketListener)(Object)this);
   }

   @Inject(method = "handleSystemChat", at = @At("TAIL"))
   private void onGameplaySystemMessage(ClientboundSystemChatPacket packet, CallbackInfo callbackInfo) {
      GameplayState.onSystemMessage(packet.content(), packet.overlay());
   }

   @Inject(method = "handleSetHealth", at = @At("TAIL"))
   private void onGameplayHealth(ClientboundSetHealthPacket packet, CallbackInfo callbackInfo) {
      if (packet.getHealth() <= 0.0F) {
         GameplayState.stopActions();
      }
   }

   @Inject(method = "handlePlayerCombatKill", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
      shift = Shift.AFTER))
   private void onGameplayDeath(ClientboundPlayerCombatKillPacket packet, CallbackInfo callbackInfo) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player != null && packet.playerId() == player.getId()) {
         GameplayState.stopActions();
      }
   }

   @Inject(method = "handleGameEvent", at = @At("TAIL"))
   private void onGameplayMode(ClientboundGameEventPacket packet, CallbackInfo callbackInfo) {
      if (packet.getEvent() == ClientboundGameEventPacket.CHANGE_GAME_MODE) {
         GameplayState.onGameMode(GameType.byId((int)packet.getParam()) == GameType.SPECTATOR);
      }
   }

   @Inject(method = "handleMovePlayer", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
      shift = Shift.AFTER), cancellable = true)
   private void onTp2BedPosition(ClientboundPlayerPositionPacket packet, CallbackInfo callbackInfo) {
      this.restoreClientRotation = false;
      if (TP2Bed.onServerPosition((ClientPacketListener)(Object)this, packet)) {
         callbackInfo.cancel();
      }
   }

   @Inject(method = "handleMovePlayer", at = @At("TAIL"))
   private void afterTp2BedPosition(ClientboundPlayerPositionPacket packet, CallbackInfo callbackInfo) {
      TP2Bed.afterServerPosition((ClientPacketListener)(Object)this);
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/ClientPacketListener;handleMovePlayer(Lnet/minecraft/network/protocol/game/ClientboundPlayerPositionPacket;)V"},
      at = @At("TAIL")
   )
   public void restoreRotationAfterPositionUpdate(ClientboundPlayerPositionPacket packet, CallbackInfo callbackInfo) {
      if (!this.restoreClientRotation) {
         return;
      }
      this.restoreClientRotation = false;
      LocalPlayer player = Minecraft.getInstance().player;
      if (player != null) {
         // The teleport acknowledgement must use the resolved server rotation.
         // Match the sent rotation before restoring the camera so the next move sends its look change.
         player.yRotLast = player.getYRot();
         player.xRotLast = player.getXRot();
         player.setYRot(this.savedClientYaw);
         player.setXRot(this.savedClientPitch);
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/ClientPacketListener;handleConfigurationStart(Lnet/minecraft/network/protocol/game/ClientboundStartConfigurationPacket;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
         shift = Shift.AFTER
      )}
   )
   private void handleConfigurationStart(ClientboundStartConfigurationPacket packet, CallbackInfo callbackInfo) {
      Southside.INSTANCE.getEventBus().dispatch(ServerSessionResetEvent.INSTANCE);
   }

   @WrapOperation(
      method = {"Lnet/minecraft/client/multiplayer/ClientPacketListener;handleCustomPayload(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;handleUnknownCustomPayload(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V"
      )}
   )
   private void wrapOnCustomPayload(ClientPacketListener clientPlayNetworkHandler, CustomPacketPayload customPayload, Operation<Void> operation) {
      Southside.INSTANCE.getEventBus().dispatch(new UnknownCustomPayloadEvent(customPayload));
      operation.call(clientPlayNetworkHandler, customPayload);
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/ClientPacketListener;handleMovePlayer(Lnet/minecraft/network/protocol/game/ClientboundPlayerPositionPacket;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;setValuesFromPositionPacket(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;Lnet/minecraft/world/entity/Entity;Z)Z",
         shift = Shift.BEFORE
      )}
   )
   public void applyRotationBeforePositionUpdate(ClientboundPlayerPositionPacket packet, CallbackInfo callbackInfo) {
      if (Minecraft.getInstance().player != null) {
         this.restoreClientRotation = true;
         this.savedClientYaw = Minecraft.getInstance().player.getYRot();
         this.savedClientPitch = Minecraft.getInstance().player.getXRot();
         LocalPlayer clientPlayerEntity = Minecraft.getInstance().player;
         Rotation rotation = getPositionUpdateRotation();
         clientPlayerEntity.setYRot(Disabler.wrapAngleTo(rotation.yaw, RotationUtils.getServerRotation().yaw));
         LocalPlayer clientPlayerEntity2 = Minecraft.getInstance().player;
         Rotation rotation2 = getPositionUpdateRotation();
         clientPlayerEntity2.setXRot(rotation2.getPitch());
      }
   }

   @Inject(method = "handleMovePlayer", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;setValuesFromPositionPacket(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;Lnet/minecraft/world/entity/Entity;Z)Z",
      shift = Shift.AFTER))
   private void afterServerPositionApplied(ClientboundPlayerPositionPacket packet, CallbackInfo callbackInfo) {
      MovementUtils.onServerPositionApplied();
   }

   @Unique
   private static Rotation getPositionUpdateRotation() {
      if (RotationUtils.rotation != null) {
         return RotationUtils.rotation;
      }
      if (RotationUtils.client.player != null) {
         return new Rotation(RotationUtils.client.player.getYRot(), RotationUtils.client.player.getXRot());
      }
      return new Rotation(0.0F, 0.0F);
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/ClientPacketListener;setValuesFromPositionPacket(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;Lnet/minecraft/world/entity/Entity;Z)Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void onSetPositionHead(PositionMoveRotation packetPosition, Set<Relative> positionFlags, Entity entity, boolean interpolate, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      if (entity instanceof RemotePlayer otherClientPlayerEntity) {
         PositionAccess positionAccess = (PositionAccess)otherClientPlayerEntity;
         PositionMoveRotation previousTarget = PositionMoveRotation.of(entity);
         PositionMoveRotation resolvedPosition = PositionMoveRotation.calculateAbsolute(previousTarget, packetPosition, positionFlags);
         boolean largeTeleport = previousTarget.position().distanceToSqr(resolvedPosition.position()) > 4096.0;

         if (interpolate && !largeTeleport) {
            entity.moveOrInterpolateTo(resolvedPosition.position(), resolvedPosition.yRot(), resolvedPosition.xRot());
            entity.setDeltaMovement(resolvedPosition.deltaMovement());
            callbackInfoReturnable.setReturnValue(true);
         } else {
            if (ServerPacketManager.deSyncing) {
               LinkedBlockingQueue<Object> packetQueue = ServerPacketManager.packetQueue;
               synchronized (packetQueue) {
                  ServerPacketManager.packetQueue.add((Runnable)() -> {
                     positionAccess.setInterpolatedPosition(resolvedPosition.position());
                     positionAccess.setTargetPosition(resolvedPosition.position());
                     entity.setPos(resolvedPosition.position());
                  });
               }

               entity.setPosRaw(resolvedPosition.position().x, resolvedPosition.position().y, resolvedPosition.position().z);
            } else {
               positionAccess.setInterpolatedPosition(resolvedPosition.position());
               positionAccess.setTargetPosition(resolvedPosition.position());
               entity.setPos(resolvedPosition.position());
            }

            entity.setDeltaMovement(resolvedPosition.deltaMovement());
            entity.setYRot(resolvedPosition.yRot());
            entity.setXRot(resolvedPosition.xRot());
            PositionMoveRotation previousRenderPosition = new PositionMoveRotation(entity.oldPosition(), Vec3.ZERO, entity.yRotO, entity.xRotO);
            PositionMoveRotation resolvedRenderPosition = PositionMoveRotation.calculateAbsolute(previousRenderPosition, packetPosition, positionFlags);
            entity.setOldPosAndRot(resolvedRenderPosition.position(), resolvedRenderPosition.yRot(), resolvedRenderPosition.xRot());
            callbackInfoReturnable.setReturnValue(false);
         }
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/ClientPacketListener;handleLogin(Lnet/minecraft/network/protocol/game/ClientboundLoginPacket;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/multiplayer/ClientLevel;addEntity(Lnet/minecraft/world/entity/Entity;)V",
         shift = Shift.BEFORE
      )}
   )
   private void beforePlayerJoinsWorld(ClientboundLoginPacket packet, CallbackInfo callbackInfo) {
      Southside.INSTANCE.getEventBus().dispatch(GameJoinPreEvent.INSTANCE);
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/ClientPacketListener;handleLogin(Lnet/minecraft/network/protocol/game/ClientboundLoginPacket;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/player/LocalPlayer;resetPos()V",
         shift = Shift.AFTER
      )}
   )
   private void afterPlayerJoinsWorld(ClientboundLoginPacket packet, CallbackInfo callbackInfo) {
      if (this.worldAlreadyLoaded) {
         Southside.INSTANCE.getEventBus().dispatch(ServerSessionResetEvent.INSTANCE);
      }

      Southside.INSTANCE.getEventBus().dispatch(GameJoinPostEvent.INSTANCE);
   }

   @ModifyVariable(
      method = {"Lnet/minecraft/client/multiplayer/ClientPacketListener;sendChat(Ljava/lang/String;)V"},
      at = @At("HEAD"),
      ordinal = 0,
      argsOnly = true
   )
   private String modifySendChatMessage(String message) {
      return Southside.INSTANCE.getModuleManager().getModuleByClass(ChatBypass.class).isEnabled()
         ? ChatBypass.bypassFilter(message)
         : message;
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/ClientPacketListener;sendChat(Ljava/lang/String;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onSendChatMessageHead(String message, CallbackInfo callbackInfo) {
      SendChatMessageEvent event = new SendChatMessageEvent(message);
      Southside.INSTANCE.getEventBus().postCancellable(event);
      if (message.startsWith(".")) {
         try {
            Southside.INSTANCE.getCommandManager().executeCommand(message.substring(1));
         } catch (CommandSyntaxException exception) {
            String error = exception.getMessage();
            if (error != null && Minecraft.getInstance().gui != null) {
               Minecraft.getInstance().gui.getChat().addMessage(
                  Component.empty().append(ChatUtils.chatPrefix)
                     .append(Component.literal(error).setStyle(Style.EMPTY.withColor(ChatFormatting.RED)))
               );
            }
         }
         MinecraftInstance.client.gui.getChat().addRecentChat(message);
         callbackInfo.cancel();
      }
      if (event.isCancelled()) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/ClientPacketListener;handleLogin(Lnet/minecraft/network/protocol/game/ClientboundLoginPacket;)V"},
      at = {@At("HEAD")}
   )
   private void captureWorldBeforeJoin(ClientboundLoginPacket packet, CallbackInfo callbackInfo) {
      this.worldAlreadyLoaded = this.level != null;
   }
}
