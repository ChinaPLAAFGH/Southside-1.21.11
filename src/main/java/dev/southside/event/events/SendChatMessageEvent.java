package dev.southside.event.events;

import dev.southside.event.Event;

public class SendChatMessageEvent extends Event {
   public String message;

   public SendChatMessageEvent(String str) {
      this.message = str;
   }

   public void setMessage(String str) {
      this.message = str;
   }

   public String getMessage() {
      return this.message;
   }
}
