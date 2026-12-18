package dev.southside.utils.network;

import net.minecraft.network.protocol.Packet;

public class DelayedPacket {
   public final Packet packet;
   public final long queuedAt;

   public Packet getPacket() {
      return this.packet;
   }

   public long getQueuedAt() {
      return this.queuedAt;
   }

   public DelayedPacket(Packet<?> packet) {
      this.packet = packet;
      this.queuedAt = System.currentTimeMillis();
   }
}
