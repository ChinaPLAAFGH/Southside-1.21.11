package dev.southside.event.events;

import net.minecraft.client.multiplayer.ClientLevel;

public class SetWorldEvent {
   public ClientLevel clientWorld;

   public ClientLevel getWorld() {
      return this.clientWorld;
   }

   public SetWorldEvent(ClientLevel clientWorld) {
      this.clientWorld = clientWorld;
   }
}
