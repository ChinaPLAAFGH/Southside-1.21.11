package dev.southside.utils.network;

import net.minecraft.ReportedException;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.server.RunningOnDifferentThreadException;
import net.minecraft.util.thread.BlockableEventLoop;
import org.slf4j.Logger;

public class PacketThreadUtils {
   public static void applyTeamPacket(Logger logger, ClientboundSetPlayerTeamPacket packet, ClientGamePacketListener listener) {
      try {
         packet.handle(listener);
      } catch (IllegalStateException exception) {
         logger.warn("Failed to handle team packet: {}", exception.getMessage());
      } catch (NullPointerException exception) {
         logger.warn("Safely suppressed NullPointerException while handling team packet: {}", exception.getMessage());
      } catch (Exception exception) {
         logger.error("Error handling team packet", exception);
      }
   }

   public static <T extends PacketListener> void forceMainThread(
      Logger logger, Packet<T> packet, T listener, net.minecraft.network.PacketProcessor executor
   ) throws RunningOnDifferentThreadException {
      if (!executor.isSameThread()) {
         executor.scheduleIfPossible(() -> dispatch(listener, packet, logger));
         throw RunningOnDifferentThreadException.RUNNING_ON_DIFFERENT_THREAD;
      }
   }

   public static <T extends PacketListener> void dispatch(T listener, Packet<T> packet, Logger logger) {
      if (!listener.shouldHandleMessage(packet)) {
         logger.debug("Ignoring packet due to disconnection: {}", packet);
         return;
      }

      try {
         if (packet instanceof ClientboundSetPlayerTeamPacket teamPacket && listener instanceof ClientGamePacketListener playListener) {
            applyTeamPacket(logger, teamPacket, playListener);
            return;
         }
         packet.handle(listener);
      } catch (Exception exception) {
         if (exception instanceof NullPointerException) {
            logger.warn("Safely suppressed NullPointerException while handling packet {}: {}", packet, exception.getMessage());
            return;
         }
         if (exception instanceof ReportedException crashException && crashException.getCause() instanceof OutOfMemoryError) {
            return;
         }
         listener.onPacketError(packet, exception);
      }
   }
}
