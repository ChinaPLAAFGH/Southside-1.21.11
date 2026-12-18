package dev.southside.utils;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

public interface ChatLogger {
   default void sendChat(String message, Object... arguments) {
      this.sendFormattedMessage(message, null, arguments);
   }

   default void sendChatError(String message, Object... arguments) {
      this.sendFormattedMessage(message, ChatFormatting.RED, arguments);
   }

   default void sendChatGray(String message, Object... arguments) {
      this.sendFormattedMessage(message, ChatFormatting.GRAY, arguments);
   }

   default void sendChatPrefix(String message, Object... arguments) {
      this.sendPlaceholderMessage(message, null, arguments);
   }

   default void sendChatInfo(String message, Object... arguments) {
      this.sendPlaceholderMessage(message, null, arguments);
   }

   default void sendChatErrorPlaceholder(String message, Object... arguments) {
      this.sendPlaceholderMessage(message, ChatFormatting.RED, arguments);
   }

   default void sendChatCaution(String message, Object... arguments) {
      this.sendPlaceholderMessage(message, ChatFormatting.RED, arguments);
   }

   default void sendChatGrayPlaceholder(String message, Object... arguments) {
      this.sendPlaceholderMessage(message, ChatFormatting.GRAY, arguments);
   }

   private void sendFormattedMessage(String message, ChatFormatting color, Object[] arguments) {
      if (message == null || Minecraft.getInstance().gui == null) {
         return;
      }

      ChatComponent chatHud = Minecraft.getInstance().gui.getChat();
      MutableComponent prefix = Component.empty().append(ChatUtils.chatPrefix);
      MutableComponent content = Component.literal(String.format(message, arguments));
      if (color != null) {
         content.setStyle(Style.EMPTY.withColor(color));
      }
      chatHud.addMessage(prefix.append(content));
   }

   private void sendPlaceholderMessage(String message, ChatFormatting color, Object[] arguments) {
      if (message == null || Minecraft.getInstance().gui == null) {
         return;
      }

      ChatComponent chatHud = Minecraft.getInstance().gui.getChat();
      MutableComponent prefix = Component.empty().append(ChatUtils.chatPrefix);
      for (Object argument : arguments) {
         message = message.replaceFirst("\\{}", argument != null ? argument.toString() : "null");
      }

      MutableComponent content = Component.literal(message);
      if (color != null) {
         content.setStyle(Style.EMPTY.withColor(color));
      }
      chatHud.addMessage(prefix.append(content));
   }
}
