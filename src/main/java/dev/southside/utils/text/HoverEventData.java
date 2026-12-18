package dev.southside.utils.text;

import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.HoverEvent.Action;

public class HoverEventData {
   public HoverEventData.HoverEventAction action;
   public TextComponent content;

   public HoverEventData(HoverEventData.HoverEventAction action, TextComponent content) {
      this.action = action;
      this.content = content;
   }

   public HoverEvent toHoverEvent() {
      return new HoverEvent.ShowText(this.content.toText());
   }

   public static HoverEventData fromJson(JsonObject jsonObject) {
      HoverEventData.HoverEventAction hoverEventAction = HoverEventData.HoverEventAction.fromId(jsonObject.get("1").getAsInt());
      TextComponent textComponent = TextComponent.fromJson(jsonObject.get("2").getAsJsonObject());
      return new HoverEventData(hoverEventAction, textComponent);
   }

   public enum HoverEventAction {
      SHOW_TEXT(true, Action.SHOW_TEXT);

      public final String name;
      public final int id;
      public final boolean enabled;
      public final Action hoverEventAction;

      public static HoverEventData.HoverEventAction fromId(int id) {
         for (HoverEventData.HoverEventAction hoverEventAction : values()) {
            if (hoverEventAction.id == id) {
               return hoverEventAction;
            }
         }

         return null;
      }

      public String getName() {
         return this.name;
      }

      public static HoverEventData.HoverEventAction fromName(String name) {
         return Enum.valueOf(HoverEventData.HoverEventAction.class, name);
      }

      public boolean isEnabled() {
         return this.enabled;
      }

      private HoverEventAction(boolean enabled, Action action) {
         this.name = "SHOW_TEXT";
         this.id = 0;
         this.enabled = enabled;
         this.hoverEventAction = action;
      }

      public Action getHoverAction() {
         return this.hoverEventAction;
      }

      @Override
      public String toString() {
         return "<action " + this.name + ">";
      }

   }
}
