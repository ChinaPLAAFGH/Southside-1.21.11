package dev.southside.event.events;

import net.minecraft.network.protocol.Packet;

public class PacketSendPostEvent {
   public Packet<?> packet;

   public PacketSendPostEvent(Packet<?> packet) {
      this.packet = packet;
   }

   public Packet<?> getPacket() {
      return this.packet;
   }
}
