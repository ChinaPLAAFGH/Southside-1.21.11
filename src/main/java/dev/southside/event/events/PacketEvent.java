package dev.southside.event.events;

import dev.southside.event.Event;
import dev.southside.event.PacketDirection;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;

public class PacketEvent extends Event {
   public PacketDirection direction;
   public Packet packet;
   public Connection clientConnection;

   public PacketEvent(PacketDirection direction, Packet<?> packet, Connection clientConnection) {
      this.direction = direction;
      this.packet = packet;
      this.clientConnection = clientConnection;
   }

   public void setPacket(Packet<?> packet) {
      this.packet = packet;
   }

   public PacketDirection getDirection() {
      return this.direction;
   }

   public boolean isSend() {
      return this.direction == PacketDirection.SEND;
   }

   public Packet<?> getPacket() {
      return this.packet;
   }

   public Connection getConnection() {
      return this.clientConnection;
   }
}
