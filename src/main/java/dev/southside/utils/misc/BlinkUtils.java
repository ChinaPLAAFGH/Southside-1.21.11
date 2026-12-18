package dev.southside.utils.misc;

import dev.southside.Southside;
import dev.southside.event.PacketDirection;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.PacketSendPostEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.MinecraftInstance;
import dev.southside.utils.math.MathUtils;
import dev.southside.utils.network.PacketUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;

public class BlinkUtils {
   public static final BlinkUtils instance = new BlinkUtils();
   public static boolean blinking = false;
   public static final List<Class<?>> cancelClasses = new ArrayList<>();
   public static final Map<Class<?>, Predicate<Packet<?>>> queuePredicates = new HashMap<>();
   public static final Map<Class<?>, Predicate<Packet<?>>> sendNowPredicates = new HashMap<>();
   public static final Map<Class<?>, Predicate<Packet<?>>> dropPredicates = new HashMap<>();
   public static final Map<Class<?>, Consumer<Packet<?>>> queueCallbacks = new HashMap<>();
   public static final Map<Class<?>, Consumer<Packet<?>>> sendCallbacks = new HashMap<>();
   public static final List<Class<?>> allowList = new ArrayList<>();
   public static LinkedBlockingQueue<Packet<?>> queuedPackets = new LinkedBlockingQueue<>();
   public static boolean replaying = false;

   public static boolean startLag(Class<?>... exemptPacketTypes) {
      if (blinking) {
         return false;
      }

      Arrays.asList(exemptPacketTypes).forEach(BlinkUtils::cancelAlways);
      blinking = true;
      return true;
   }

   public static void reset() {
      blinking = false;
      replaying = false;
      flush();
      cancelClasses.clear();
      sendNowPredicates.clear();
      queueCallbacks.clear();
      sendCallbacks.clear();
      dropPredicates.clear();
      allowList.clear();
      queuedPackets.clear();
   }

   public static void allowOnlyClasses(Class<?>... packetTypes) {
      allowList.addAll(Arrays.asList(packetTypes));
   }

   public static void cancelAlways(Class<?> packetType) {
      cancelClasses.add(packetType);
      sendNowPredicates.put(packetType, ignored -> true);
   }

   public static void restoreCancelFilter(Class<?> packetType) {
      cancelClasses.remove(packetType);
   }

   public static void clearCancelFilters() {
      cancelClasses.clear();
   }

   public static void putQueuePredicate(Class<?> packetType, Predicate<Packet<?>> predicate) {
      queuePredicates.put(packetType, predicate);
   }

   public static void putSendNowPredicate(Class<?> packetType, Predicate<Packet<?>> predicate) {
      sendNowPredicates.put(packetType, predicate);
   }

   public static void putDropPredicate(Class<?> packetType, Predicate<Packet<?>> predicate) {
      dropPredicates.put(packetType, predicate);
   }

   public static void putQueueCallback(Class<?> packetType, Consumer<Packet<?>> callback) {
      queueCallbacks.put(packetType, callback);
   }

   public static void putSendCallback(Class<?> packetType, Consumer<Packet<?>> callback) {
      sendCallbacks.put(packetType, callback);
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (MinecraftInstance.client.getConnection() == null) {
         reset();
      }

      if (blinking) {
         // These packets separate buffered ticks and are consumed during replay.
         queuedPackets.add(new ServerboundKeepAlivePacket(MathUtils.secureRandom.nextLong()));
      }
   }

   public static boolean shouldSendNow(Packet<?> packet) {
      if (!blinking || replaying) {
         return true;
      }

      queueCallbacks.forEach((packetType, callback) -> notifyMatchingCallback(packet, packetType, callback));

      for (Class<?> packetType : cancelClasses) {
         if (packetType.isAssignableFrom(packet.getClass())) {
            return true;
         }
      }

      for (var entry : sendNowPredicates.entrySet()) {
         if (entry.getKey().isAssignableFrom(packet.getClass()) && entry.getValue().test(packet)) {
            return true;
         }
      }

      if (!allowList.isEmpty() && !allowList.contains(packet.getClass())) {
         return true;
      }

      // Evaluate every matching predicate, even after one suppresses enqueuing.
      boolean suppressQueue = false;
      for (var entry : queuePredicates.entrySet()) {
         if (entry.getKey().isAssignableFrom(packet.getClass()) && entry.getValue().test(packet)) {
            suppressQueue = true;
         }
      }

      if (!suppressQueue) {
         queuedPackets.add(packet);
      }
      return false;
   }

   private static void notifyMatchingCallback(Packet<?> packet, Class<?> packetType, Consumer<Packet<?>> callback) {
      if (packetType.isAssignableFrom(packet.getClass())) {
         callback.accept(packet);
      }
   }

   public static void flush() {
      sendQueuedPackets(queuedPackets.size(), true);
   }

   public static void flushAllBuffered(boolean stopAtTickMarker) {
      replayQueuedPackets(queuedPackets.size(), true, stopAtTickMarker);
   }

   public static void sendQueuedPackets(int packetLimit, boolean sendThroughConnection) {
      replayQueuedPackets(packetLimit, sendThroughConnection, false);
   }

   public static void replayQueuedPackets(int packetLimit, boolean sendThroughConnection, boolean stopAtTickMarker) {
      int sentCount = 0;

      try {
         while (!queuedPackets.isEmpty()) {
            Packet<?> packet = queuedPackets.take();
            if (packet instanceof ServerboundKeepAlivePacket) {
               if (stopAtTickMarker) {
                  break;
               }
               continue;
            }
            if (shouldDropOnReplay(packet)) {
               continue;
            }

            sendCallbacks.forEach((packetType, callback) -> notifyMatchingCallback(packet, packetType, callback));
            sentCount++;
            replayPacket(packet, sendThroughConnection);
            if (sentCount >= packetLimit) {
               break;
            }
         }
      } catch (Exception exception) {
         Southside.LOGGER.error("Unexpected error in BlinkUtils", exception);
      }
   }

   private static boolean shouldDropOnReplay(Packet<?> packet) {
      for (var entry : dropPredicates.entrySet()) {
         if (entry.getKey().isAssignableFrom(packet.getClass()) && entry.getValue().test(packet)) {
            return true;
         }
      }
      return false;
   }

   public static void sendPacketNow(Packet<?> packet, boolean postPreSendEvent) {
      if (postPreSendEvent) {
         PacketEvent packetEvent = new PacketEvent(PacketDirection.SEND, packet, MinecraftInstance.client.getConnection().getConnection());
         Southside.INSTANCE.getEventBus().postCancellable(packetEvent);
         if (packetEvent.isCancelled()) {
            return;
         }
      }

      replayPacket(packet, true);
   }

   private static void replayPacket(Packet<?> packet, boolean sendThroughConnection) {
      replaying = true;
      if (sendThroughConnection) {
         if (PacketUtils.client.getConnection() != null) {
            PacketUtils.client.getConnection().getConnection().send(packet, null);
            Southside.INSTANCE.getEventBus().post(new PacketSendPostEvent(packet));
         }
      } else {
         MinecraftInstance.client.getConnection().send(packet);
      }

      replaying = false;
   }
}
