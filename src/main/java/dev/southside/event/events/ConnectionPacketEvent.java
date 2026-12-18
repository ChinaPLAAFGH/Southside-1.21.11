package dev.southside.event.events;

import dev.southside.event.Event;
import dev.southside.event.PacketDirection;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;

public class ConnectionPacketEvent extends Event {
   public Connection connection;
   public PacketListener packetListener;
   public Packet<?> packet;
   public PacketDirection direction;

   public ConnectionPacketEvent(Connection clientConnection, PacketListener packetListener, Packet<?> packet, PacketDirection packetDirection) {
      this.connection = clientConnection;
      this.packetListener = packetListener;
      this.packet = packet;
      this.direction = packetDirection;
   }
}
