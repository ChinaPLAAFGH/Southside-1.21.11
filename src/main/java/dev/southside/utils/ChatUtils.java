package dev.southside.utils;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

public interface ChatUtils {
   Component chatPrefix = Component.empty()
      .append(Component.literal("[").setStyle(Style.EMPTY.withColor(ChatFormatting.GRAY)))
      .append(Component.literal("S").setStyle(Style.EMPTY.withColor(ChatFormatting.DARK_AQUA)))
      .append(Component.literal("] ").setStyle(Style.EMPTY.withColor(ChatFormatting.GRAY)));

   static void sendInfo(Component text) {
      sendStyledMessage(text, ChatFormatting.GRAY);
   }

   static void info(String message, Object... arguments) {
      if (message == null || Minecraft.getInstance().gui == null) {
         return;
      }
      for (Object argument : arguments) {
         message = message.replaceFirst("\\{}", argument != null ? argument.toString() : "null");
      }
      Minecraft.getInstance().gui.getChat().addMessage(Component.empty().append(chatPrefix).append(Component.literal(message)));
   }

   static void sendError(Component text) {
      sendStyledMessage(text, ChatFormatting.RED);
   }

   private static void sendStyledMessage(Component text, ChatFormatting color) {
      if (text != null && Minecraft.getInstance().gui != null) {
         Minecraft.getInstance().gui.getChat().addMessage(
            Component.empty().append(chatPrefix).append(text).setStyle(Style.EMPTY.withColor(color)));
      }
   }

}
