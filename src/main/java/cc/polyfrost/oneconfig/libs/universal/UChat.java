package cc.polyfrost.oneconfig.libs.universal;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class UChat {
   public static void chat(String message) {
      Minecraft.getInstance().gui.getChat().addMessage(Component.literal(message));
   }

   public static void say(String message) {
      UMinecraft.getMinecraft().player.connection.sendChat(message);
   }
}
