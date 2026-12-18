package dev.southside.gui.hud;
import dev.southside.mixin.hud.ChatHudAccessor;
import net.minecraft.client.GuiMessage.Line;
import net.minecraft.client.GuiMessageTag.Icon;
import net.minecraft.client.gui.GuiGraphics;
public final class ChatHudLayout {
    private ChatHudLayout() {}
    public static int invokeGetIndicatorX(ChatHudAccessor chat, Line line) { return line.getTagIconLeft(chat.getClient().font); }

    public static double invokeToChatLineX(ChatHudAccessor chat, double mouseX) { return mouseX / chat.invokeGetChatScale() - 4; }

    public static double invokeToChatLineY(ChatHudAccessor chat, double mouseY) { return (chat.getClient().getWindow().getGuiScaledHeight() - mouseY - 40) / (chat.invokeGetChatScale() * chat.invokeGetLineHeight()); }

    public static void invokeDrawIndicatorIcon(ChatHudAccessor chat, GuiGraphics context, int x, int y, Icon icon) { icon.draw(context, x, y - icon.height); }

    public static double invokeGetMessageOpacityMultiplier(int age) {
      double opacity = Math.clamp((1.0 - age / 200.0) * 10, 0, 1);
      return opacity * opacity;
   }

    public static int invokeGetMessageIndex(ChatHudAccessor chat, double chatX, double chatY) {
      if (!chat.invokeIsChatFocused() || chatX < -4 || chatX > chat.invokeGetWidth() / chat.invokeGetChatScale() + 4 || chatY < 0 || chatY >= chat.invokeGetVisibleLineCount()) return -1;
      int index = (int)Math.floor(chatY) + chat.getScrolledLines();
      if (index >= chat.getVisibleMessages().size()) return -1;
      while (index + 1 < chat.getVisibleMessages().size() && !chat.getVisibleMessages().get(index).endOfEntry()) index++;
      return index;
   }
}
