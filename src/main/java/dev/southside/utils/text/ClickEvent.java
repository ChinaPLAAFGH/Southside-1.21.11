package dev.southside.utils.text;

import com.google.gson.JsonObject;
import net.minecraft.network.chat.ClickEvent.Action;

public class ClickEvent {
   public final ClickEvent.ClickAction clickAction;
   public final String value;

   public ClickEvent.ClickAction getClickAction() {
      return this.clickAction;
   }

   public ClickEvent(ClickEvent.ClickAction clickAction, String value) {
      this.clickAction = clickAction;
      this.value = value;
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj != null && this.getClass() == obj.getClass()) {
         ClickEvent clickEvent = (ClickEvent)obj;
         return this.clickAction == clickEvent.clickAction && this.value.equals(clickEvent.value);
      } else {
         return false;
      }
   }

   public static ClickEvent fromJson(JsonObject jsonObject) {
      ClickEvent.ClickAction clickAction = ClickEvent.ClickAction.fromNumericId(jsonObject.get("1").getAsInt());
      String value = jsonObject.get("2").getAsString();
      return new ClickEvent(clickAction, value);
   }

   @Override
   public String toString() {
      return "ClickEvent{action=" + this.clickAction.toString() + ", value='" + this.value + "'}";
   }

   public String getValue() {
      return this.value;
   }

   public net.minecraft.network.chat.ClickEvent toMinecraftClickEvent() {
      return switch (this.clickAction) {
         case OPEN_URL -> new net.minecraft.network.chat.ClickEvent.OpenUrl(java.net.URI.create(this.value));
         case OPEN_FILE -> new net.minecraft.network.chat.ClickEvent.OpenFile(this.value);
         case RUN_COMMAND -> new net.minecraft.network.chat.ClickEvent.RunCommand(this.value);
         case SUGGEST_COMMAND -> new net.minecraft.network.chat.ClickEvent.SuggestCommand(this.value);
         case CHANGE_PAGE -> new net.minecraft.network.chat.ClickEvent.ChangePage(Integer.parseInt(this.value));
         case COPY_TO_CLIPBOARD -> new net.minecraft.network.chat.ClickEvent.CopyToClipboard(this.value);
      };
   }

   @Override
   public int hashCode() {
      return 31 * this.clickAction.hashCode() + this.value.hashCode();
   }

   public enum ClickAction {
      OPEN_URL("open_url", true, 0, Action.OPEN_URL),
      OPEN_FILE("open_file", false, 1, Action.OPEN_FILE),
      RUN_COMMAND("run_command", true, 2, Action.RUN_COMMAND),
      SUGGEST_COMMAND("suggest_command", true, 3, Action.SUGGEST_COMMAND),
      CHANGE_PAGE("change_page", true, 4, Action.CHANGE_PAGE),
      COPY_TO_CLIPBOARD("copy_to_clipboard", true, 5, Action.COPY_TO_CLIPBOARD);

      public final boolean allowedInVanilla;
      public final String id;
      public final int numericId;
      public final Action clickEventAction;

      public boolean isAllowedInVanilla() {
         return this.allowedInVanilla;
      }

      public static ClickEvent.ClickAction fromNumericId(int id) {
         for (ClickEvent.ClickAction clickAction : values()) {
            if (clickAction.numericId == id) {
               return clickAction;
            }
         }

         return null;
      }

      public static ClickEvent.ClickAction fromName(String name) {
         return Enum.valueOf(ClickEvent.ClickAction.class, name);
      }

      private ClickAction(String id, boolean allowedInVanilla, int numericId, Action action) {
         this.id = id;
         this.allowedInVanilla = allowedInVanilla;
         this.numericId = numericId;
         this.clickEventAction = action;
      }

      public String getId() {
         return this.id;
      }
   }
}
