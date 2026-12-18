package dev.southside.manager;

import dev.southside.utils.network.PacketUtils;

import dev.southside.Southside;
import dev.southside.event.PacketDirection;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.QueuedPacketEvent;
import dev.southside.utils.player.MovementUtils;
import java.util.concurrent.LinkedBlockingQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;

public final class ServerPacketManager {
   public static Minecraft client = Minecraft.getInstance();
   public static volatile boolean deSyncing = false;
   private static Object holdOwner;
   public static LinkedBlockingQueue<Object> packetQueue = new LinkedBlockingQueue<>();
   public static int deSyncTick;
   public static int holdLimit = 0;

   public static void setup() {
      synchronized (packetQueue) {
         // An existing consumer (for example NoSlow) takes responsibility for releasing the queue.
         holdOwner = null;
         deSyncing = true;
      }
   }

   public static boolean tryHold(Object owner) {
      synchronized (packetQueue) {
         if (deSyncing) return false;
         holdOwner = owner;
         deSyncing = true;
         return true;
      }
   }

   public static boolean isHeldBy(Object owner) {
      synchronized (packetQueue) {
         return deSyncing && holdOwner == owner;
      }
   }

   public static void releaseHold(Object owner, boolean discard) {
      synchronized (packetQueue) {
         if (holdOwner != owner) return;
         holdOwner = null;
         if (discard) {
            releaseAll();
         } else {
            reset(false);
         }
      }
   }

   public static boolean queuePacket(Packet<?> packet) {
      if (client.screen instanceof ConnectScreen) {
         releaseAll();
         return false;
      } else {
         LinkedBlockingQueue<Object> linkedBlockingQueue = packetQueue;
         synchronized (linkedBlockingQueue) {
            if (deSyncing) {
               Southside.INSTANCE.getEventBus().postCancellable(new QueuedPacketEvent(packet));
               if (PacketUtils.shouldQueuePacket(packet)) {
                  packetQueue.add(packet);
                  return true;
               }
            }

            return false;
         }
      }
   }

   public static void flushAndHold() {
      if (deSyncing) {
         packetQueue.add(new ServerboundKeepAlivePacket(-1337L));
      }
   }

   private ServerPacketManager() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   public static void releaseAll() {
      synchronized (packetQueue) {
         holdOwner = null;
         deSyncing = false;
         deSyncTick = 0;
         packetQueue.clear();
      }
   }

   public static void tick() {
      if (deSyncing) {
         deSyncTick++;
      }
   }

   public static void reset() {
      reset(true);
   }

   public static void reset(boolean dispatchEvents) {
      try {
         if (client.getConnection() == null) {
            releaseAll();
            return;
         }
         while (true) {
            LinkedBlockingQueue<Object> queue = packetQueue;
            Packet<?> packet;
            synchronized (queue) {
               Object queued = packetQueue.poll();
               if (queued instanceof Packet<?> queuedPacket) {
                  packet = queuedPacket;
               } else if (queued instanceof Runnable action) {
                  action.run();
                  continue;
               } else {
                  holdOwner = null;
                  deSyncing = false;
                  deSyncTick = 0;
                  break;
               }
            }
            if (packet instanceof ServerboundKeepAlivePacket) {
               continue;
            }
            replayPacket(packet, dispatchEvents);
         }
      } catch (Exception ignored) {
      }
   }

   @SuppressWarnings({"rawtypes", "unchecked"})
   public static void applyQueuedPacket(Packet<?> packet) {
      ((Packet)packet).handle(client.getConnection());
   }

   public static void releaseTick(boolean dispatchEvents) {
      if (client.getConnection() == null) {
         releaseAll();
         return;
      }
      while (true) {
         Packet<?> packet;
         synchronized (packetQueue) {
            Object queued = packetQueue.poll();
            if (queued instanceof Runnable action) {
               action.run();
               continue;
            }
            if (!(queued instanceof Packet<?> queuedPacket)) {
               deSyncTick = 0;
               return;
            }
            packet = queuedPacket;
         }
         if (packet instanceof ServerboundKeepAlivePacket) {
            deSyncTick = Math.max(0, deSyncTick - 1);
            return;
         }
         replayPacket(packet, dispatchEvents);
      }
   }

   private static void replayPacket(Packet<?> packet, boolean dispatchEvents) {
      if (dispatchEvents) {
         PacketEvent event = new PacketEvent(PacketDirection.RECEIVE, packet, client.getConnection().getConnection());
         Southside.INSTANCE.getEventBus().postCancellable(event);
         if (event.isCancelled()) {
            return;
         }
      }
      MovementUtils.onPacketReceived(packet);
      try {
         applyQueuedPacket(packet);
      } catch (Exception exception) {
         Southside.LOGGER.error("Unexpected error in ServerPacketManager", exception);
      }
   }

   public static void setHoldLimit(int limit) {
      holdLimit = limit;
   }
}
