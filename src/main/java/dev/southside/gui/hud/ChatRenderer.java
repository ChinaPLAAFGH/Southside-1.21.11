package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.gui.animations.CubicBezier;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import dev.southside.gui.animation.ChatLineAnimations;
import dev.southside.mixin.hud.ChatHudAccessor;
import dev.southside.utils.render.Glass;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.GuiMessage.Line;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

public class ChatRenderer {
   private static final Minecraft minecraftClient = Minecraft.getInstance();
   // GuiMessage.Line is immutable. Evicted history must not be retained by its animation.
   private static final Map<Line, ChatLineAnimations> lineAnimations = new WeakHashMap<>();
   private static ChatLineAnimations backgroundAnimations;
   private static ChatLineAnimations openStateAnimation;
   private static boolean chatOpen;
   private static CubicBezier scrollAnimation;
   private static int lastScroll;
   private static float smoothedScroll;
   private static CubicBezier newLineSlideAnimation;
   private static Line lastTopLine;
   private static float newLineSlideOffset;

   public static void renderChat(GuiGraphics context, int tick, int mouseX, int mouseY) {
      ChatHudAccessor chat = (ChatHudAccessor) minecraftClient.gui.getChat();
      if (chat.invokeIsChatHidden()) {
         return;
      }
      int visibleLineCount = chat.invokeGetVisibleLineCount();
      int messageCount = chat.getVisibleMessages().size();
      int scroll = chat.getScrolledLines();
      boolean focused = chat.invokeIsChatFocused();
      boolean canShowChat = focused || visibleLineCount > 0;
      if (chatOpen != canShowChat) {
         if (openStateAnimation == null) {
            openStateAnimation = new ChatLineAnimations(200, 0.0F, 0.0F, chatOpen ? 1.0F : 0.0F, 0.0F, 0.0F);
         }
         openStateAnimation.animateTo(200, 0.0F, 0.0F, canShowChat ? 1.0F : 0.0F);
         chatOpen = canShowChat;
      }

      if (lastScroll != scroll) {
         lastScroll = scroll;
         float start = scrollAnimation != null && !scrollAnimation.isFinished()
            ? scrollAnimation.get() : smoothedScroll;
         scrollAnimation = new CubicBezier(new float[]{0.25F, 0.01F, 0.25F, 1.0F}, 300.0F, start, (float) scroll, false);
      }
      float currentScroll = (float) scroll;
      if (scrollAnimation != null && !scrollAnimation.isFinished()) {
         currentScroll = scrollAnimation.get();
      }
      smoothedScroll = currentScroll;
      if (messageCount <= 0) {
         lastTopLine = null;
         if (!lineAnimations.isEmpty()) lineAnimations.clear();
         renderCollapsedBackground(context, chat, openStateAnimation == null ? 1.0F : openStateAnimation.getAlpha());
         return;
      }
      updateNewLineSlide(chat, scroll);
      drawChatPanel(context, chat, tick, mouseX, mouseY, focused, canShowChat, currentScroll, visibleLineCount,
         openStateAnimation == null ? 1.0F : openStateAnimation.getAlpha());
   }

   private static ChatLineAnimations createLineAnimation(Line unused) {
      ChatLineAnimations animation = new ChatLineAnimations(800, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
      animation.animateTo(800, 0.0F, 0.0F, 1.0F);
      return animation;
   }

   private static void drawChatPanel(GuiGraphics context, ChatHudAccessor chat, int tick, int mouseX, int mouseY,
      boolean focused, boolean limitMessageAge, float scroll, int visibleLineCount, float openAlpha) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      float scale = (float) chat.invokeGetChatScale();
      int windowHeight = context.guiHeight();
      context.pose().pushMatrix();
      context.pose().scale(scale, scale);
      context.pose().translate(4.0F, 0.0F);
      int bottom = Mth.floor((float) (windowHeight - 40) / scale);
      int hoveredLine = ChatHudLayout.invokeGetMessageIndex(chat, ChatHudLayout.invokeToChatLineX(chat, (double) mouseX), ChatHudLayout.invokeToChatLineY(chat, (double) mouseY));
      double chatOpacity = chat.getClient().options.chatOpacity().get() * 0.9 + 0.1;
      double backgroundOpacity = chat.getClient().options.textBackgroundOpacity().get();
      double spacing = chat.getClient().options.chatLineSpacing().get();
      int lineHeight = chat.invokeGetLineHeight();
      int textYOffset = (int) Math.round(-8.0 * (spacing + 1.0) + 4.0 * spacing);
      ChatSize size = measureVisibleChat(chat, tick, focused, limitMessageAge, lineHeight, visibleLineCount);
      if (backgroundAnimations == null) {
         backgroundAnimations = new ChatLineAnimations(200, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F);
      }
      if (openAlpha > 0.0F) {
         backgroundAnimations.animateBackground(200, (float) size.width(), (float) size.height(), 1.0F);
      } else {
         backgroundAnimations.animateBackground(200, 0.0F, 0.0F, 0.0F);
      }
      float width = backgroundAnimations.getBackgroundWidth();
      float height = backgroundAnimations.getBackgroundHeight();
      float alpha = backgroundAnimations.getBackgroundAlpha() * openAlpha;
      if ((size.height() > 0 || height > 0.1F) && alpha > 0.0F && backgroundOpacity > 0.0) {
         int opacity = (int) (255.0 * backgroundOpacity * (double) alpha);
         renderer.setupAndDraw(true, vg -> drawChatBackground(renderer, bottom, height, width, opacity, vg));
      }

      float left = -4.0F;
      float top = (float) bottom - height + 3.0F;
      float right = width + 6.0F;
      float lowerEdge = (float) bottom - 1.0F;
      int clipLeft = Mth.floor((left + 4.0F - 2.0F) * scale);
      int clipTop = Mth.floor((top - 4.0F) * scale);
      int clipRight = Mth.ceil((right + 4.0F + 2.0F) * scale);
      int clipBottom = Mth.ceil((lowerEdge + 3.0F) * scale);
      context.enableScissor(clipLeft, clipTop, clipRight, clipBottom);
      drawChatLines(context, chat, tick, focused, limitMessageAge, chatOpacity, lineHeight, textYOffset,
         bottom, hoveredLine, scroll, visibleLineCount, openAlpha, newLineSlideOffset);
      context.disableScissor();
      context.pose().popMatrix();
   }

   private static void drawChatLines(GuiGraphics context, ChatHudAccessor chat, int tick, boolean focused,
      boolean limitMessageAge, double chatOpacity, int lineHeight, int textYOffset, int bottom,
      int hoveredLine, float scroll, int visibleLineCount, float openAlpha, float slideOffset) {
      int first = Math.max(0, (int) Math.floor(scroll) - 1);
      int end = Math.min(chat.getVisibleMessages().size(), (int) Math.ceil(scroll) + visibleLineCount + 1);
      for (int index = first; index < end; index++) {
         Line line = chat.getVisibleMessages().get(index);
         if (line == null) {
            continue;
         }
         int age = tick - line.addedTime();
         if (!(age < 200 || focused || !limitMessageAge)) {
            continue;
         }
         double ageOpacity = focused ? 1.0 : ChatHudLayout.invokeGetMessageOpacityMultiplier(age);
         int opacity = (int) (255.0 * ageOpacity * chatOpacity);
         if (opacity <= 3) {
            continue;
         }
         ChatLineAnimations animation = lineAnimations.computeIfAbsent(line, ChatRenderer::createLineAnimation);
         if (animation.getAlphaTarget() < 0.999F) {
            animation.animateTo(800, 0.0F, 0.0F, 1.0F);
         }
         float animationAlpha = animation.getAlpha();
         float initialFade = Mth.clamp(((float) age + 1.0F) / 5.0F, 0.0F, 1.0F);
         float alpha = animationAlpha * openAlpha * initialFade;
         int textAlpha = (int) ((float) opacity * alpha);
         if (textAlpha <= 3) {
            continue;
         }
         float relativeIndex = (float) index - scroll;
         int lineY = bottom - (int) (relativeIndex * (float) lineHeight);
         int shiftedY = lineY + (int) slideOffset;
         int textY = shiftedY + textYOffset;
         GuiMessageTag indicator = line.tag();
         if (indicator != null) {
            int color = indicator.indicatorColor() & 16777215 | textAlpha << 24;
            context.fill(-4, shiftedY - lineHeight, -2, shiftedY, color);
            if (index == hoveredLine && indicator.icon() != null) {
               int indicatorX = ChatHudLayout.invokeGetIndicatorX(chat, line);
               ChatHudLayout.invokeDrawIndicatorIcon(chat, context, indicatorX, textY + 9, indicator.icon());
            }
         }
         context.drawString(chat.getClient().font, line.content(),
            (int) animation.getXOffset(), textY, 16777215 + (textAlpha << 24));
      }
   }

   private static ChatSize measureVisibleChat(ChatHudAccessor chat, int tick, boolean focused, boolean limitMessageAge, int lineHeight, int count) {
      int height = 0;
      int width = 0;
      List<Line> lines = chat.getVisibleMessages();
      int start = Math.max(0, chat.getScrolledLines());
      int end = Math.min(lines.size(), start + count);
      for (int i = start; i < end; i++) {
         Line line = lines.get(i);
         if (line == null) continue;
         int age = tick - line.addedTime();
         if (age < 200 || focused || !limitMessageAge) {
            height += lineHeight;
            int lineWidth = chat.getClient().font.width(line.content());
            if (lineWidth > width) {
               width = lineWidth;
            }
         }
      }
      return new ChatSize(height, width);
   }

   private static void drawChatBackground(NanoVGHelper renderer, int bottom, float height, float width, int opacity, long vg) {
      Glass.panel(vg, -4.0F, (float) bottom - height, width + 10.0F, height + 2.0F, 3.0F,
         Glass.Style.DARK, opacity / 255.0F, 0.0F);
   }

   private static void renderCollapsedBackground(GuiGraphics context, ChatHudAccessor chat, float openAlpha) {
      if (backgroundAnimations != null) {
         backgroundAnimations.animateBackground(200, 0.0F, 0.0F, 0.0F);
      }
      float scale = (float) chat.invokeGetChatScale();
      int windowHeight = context.guiHeight();
      int bottom = Mth.floor((float) (windowHeight - 40) / scale);
      context.pose().pushMatrix();
      context.pose().scale(scale, scale);
      context.pose().translate(4.0F, 0.0F);
      double backgroundOpacity = chat.getClient().options.textBackgroundOpacity().get();
      if (backgroundAnimations != null) {
         float width = backgroundAnimations.getBackgroundWidth();
         float height = backgroundAnimations.getBackgroundHeight();
         float alpha = backgroundAnimations.getBackgroundAlpha() * openAlpha;
         if (alpha > 0.0F) {
            int opacity = (int) (255.0 * backgroundOpacity * (double) alpha);
            context.fill(-4, bottom - (int) height, (int) width + 8, bottom, opacity << 24);
         }
      }
      context.pose().popMatrix();
   }

   private static void updateNewLineSlide(ChatHudAccessor chat, int scroll) {
      if (chat.getVisibleMessages().isEmpty()) {
         newLineSlideOffset = 0.0F;
         lastTopLine = null;
         return;
      }
      Line topLine = chat.getVisibleMessages().getFirst();
      if (lastTopLine != null && topLine != lastTopLine && scroll == 0) {
         float lineHeight = (float) chat.invokeGetLineHeight();
         newLineSlideAnimation = new CubicBezier(new float[]{0.22F, 1.0F, 0.36F, 1.0F}, 180.0F, lineHeight, 0.0F, false);
      }
      lastTopLine = topLine;
      newLineSlideOffset = newLineSlideAnimation != null && !newLineSlideAnimation.isFinished()
         ? newLineSlideAnimation.get() : 0.0F;
   }

   private record ChatSize(int height, int width) {
   }
}
