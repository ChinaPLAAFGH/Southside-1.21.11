package dev.southside.utils.network;

import dev.southside.event.events.PacketSendPostEvent;
import com.google.common.reflect.TypeToken;
import dev.southside.Southside;
import dev.southside.utils.MinecraftInstance;
import dev.southside.utils.types.Rotation;
import dev.southside.utils.rotation.RotationUtils;
import java.util.HashMap;
import net.minecraft.client.multiplayer.prediction.PredictiveAction;
import net.minecraft.network.ServerboundPacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.network.protocol.game.ClientboundClearTitlesPacket;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundResetScorePacket;
import net.minecraft.network.protocol.game.ClientboundRotateHeadPacket;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.RunningOnDifferentThreadException;
import net.minecraft.world.InteractionHand;

public class PacketUtils implements MinecraftInstance {
   public static int movementPacketsSincePositionUpdate = 0;
   public static final HashMap<Class<?>, PacketFlow> networkSideCache = new HashMap<>();

   public static void switchRotationAndUseItem(Rotation rotation) {
      if (client.gameMode != null) {
         Rotation currentRotation = RotationUtils.rotation;
         Rotation rotation2 = new Rotation(currentRotation.yaw, currentRotation.pitch, currentRotation.targetPosition, currentRotation.sourcePosition);
         RotationUtils.rotation = rotation;
         client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
         RotationUtils.rotation = rotation2;
      }
   }

   public static void sendOrApplyPacket(Packet packet) {
      try {
         if (client.getConnection() == null) {
            return;
         }

         PacketFlow networkSide = resolveNetworkSide(packet.getClass());
         switch (networkSide) {
            case CLIENTBOUND:
               packet.handle(client.getConnection());
               break;
            case SERVERBOUND:
               if (client.getConnection() != null) {
                  client.getConnection().getConnection().send(packet, null);
                  Object obj = Southside.INSTANCE.getEventBus().post(new PacketSendPostEvent(packet));
               }
         }
      } catch (RunningOnDifferentThreadException offThreadException) {
      } catch (Throwable throwable) {
         Southside.LOGGER.error("Unexpected error in PacketUtils", throwable);
      }
   }

   public static void sendSequencedPacket(PredictiveAction sequencedPacketCreator) {
      client.gameMode.startPrediction(client.level, sequencedPacketCreator);
   }

   public static void sendOrQueuePacket(Packet packet) {
      try {
         if (client.getConnection() == null) {
            return;
         }

         PacketFlow networkSide = resolveNetworkSide(packet.getClass());
         switch (networkSide) {
            case CLIENTBOUND:
               packet.handle(client.getConnection());
               break;
            case SERVERBOUND:
               sendPacket(packet);
         }
      } catch (RunningOnDifferentThreadException offThreadException) {
      } catch (Throwable throwable) {
         Southside.LOGGER.error("Unexpected error in PacketUtils", throwable);
      }
   }

   public static void sendPacketNoEvent(Packet<?> packet) {
      if (client.getConnection() != null) {
         client.getConnection().getConnection().send(packet, null);
         Southside.INSTANCE.getEventBus().post(new PacketSendPostEvent(packet));
      }
   }

   public static PacketFlow resolveNetworkSide(Class<?> packetClass) {
      if (networkSideCache.containsKey(packetClass)) {
         return networkSideCache.get(packetClass);
      }

      PacketFlow side = PacketFlow.CLIENTBOUND;
      try {
         TypeToken<?> listenerType = TypeToken.of(packetClass).resolveType(Packet.class.getTypeParameters()[0]);
         if (listenerType.isSubtypeOf(ServerboundPacketListener.class)) {
            side = PacketFlow.SERVERBOUND;
         }
      } catch (Throwable throwable) {
      }

      networkSideCache.put(packetClass, side);
      return side;
   }

   public static boolean shouldQueuePacket(Packet packet) {
      return !(packet instanceof ClientboundPlayerChatPacket)
         && !(packet instanceof ClientboundSetDisplayObjectivePacket)
         && !(packet instanceof ClientboundSetEquipmentPacket)
         && !(packet instanceof ClientboundClearTitlesPacket)
         && !(packet instanceof ClientboundSetTitleTextPacket)
         && !(packet instanceof ClientboundBossEventPacket)
         && !(packet instanceof ClientboundRemoveEntitiesPacket)
         && !(packet instanceof ClientboundSetHealthPacket)
         && !(packet instanceof ClientboundSetObjectivePacket)
         && !(packet instanceof ClientboundResetScorePacket)
         && !(packet instanceof ClientboundSetScorePacket)
         && !(packet instanceof ClientboundSetSubtitleTextPacket)
         && !(packet instanceof ClientboundSetTitlesAnimationPacket)
         && !(packet instanceof ClientboundSoundPacket)
         && !(packet instanceof ClientboundSoundEntityPacket)
         && !(packet instanceof ClientboundRotateHeadPacket)
         && !(packet instanceof ClientboundMoveEntityPacket)
         && !(packet instanceof ClientboundTeleportEntityPacket)
         && !(packet instanceof ClientboundEntityPositionSyncPacket)
         && !(packet instanceof ClientboundKeepAlivePacket)
         && !(packet instanceof ClientboundDamageEventPacket);
   }

   public static void trackMovementPacket(Packet<?> packet) {
      if (packet instanceof ServerboundMovePlayerPacket playerMoveC2SPacket) {
         if (playerMoveC2SPacket.hasPosition()) {
            movementPacketsSincePositionUpdate = 0;
         } else {
            movementPacketsSincePositionUpdate++;
         }
      }
   }

   public static void sendPacket(Packet packet) {
      if (client.getConnection() != null) {
         client.getConnection().send(packet);
      }
   }
}
