package dev.southside.event.events;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public class UnknownCustomPayloadEvent {
   public CustomPacketPayload customPayload;

   public UnknownCustomPayloadEvent(CustomPacketPayload customPayload) {
      this.customPayload = customPayload;
   }

   public CustomPacketPayload getPayload() {
      return this.customPayload;
   }
}
