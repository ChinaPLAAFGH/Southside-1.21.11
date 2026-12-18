package dev.southside.utils;

import dev.southside.Southside;
import dev.southside.event.events.SetScreenEvent;
import dev.southside.orbit.EventHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;

public class AutoReport {
   private static final Minecraft mc = Minecraft.getInstance();
   private static boolean pendingReport;

   public static void startReport(String playerName) {
      if (mc.player == null || mc.player.connection == null) {
         sendMessage("Player is not in game.", ChatFormatting.RED);
         return;
      }
      pendingReport = true;
      Southside.INSTANCE.getEventBus().subscribeClass(AutoReport.class);
      mc.player.connection.sendCommand("report " + playerName);
      sendMessage("Sending report for " + playerName + "...", null);
   }

   @EventHandler
   public static void onSetScreen(SetScreenEvent event) {
      if (pendingReport && event.screen instanceof ContainerScreen screen) {
         pendingReport = false;
         new Thread(() -> awaitReportMenu(screen)).start();
      }
   }

   private static void awaitReportMenu(ContainerScreen screen) {
      long startedAt = System.currentTimeMillis();
      while (System.currentTimeMillis() - startedAt < 2000L) {
         for (Slot slot : screen.getMenu().slots) {
            if (slot.getItem().getItem() == Items.DIAMOND_SWORD) {
               mc.execute(() -> submitReport(screen, slot));
               return;
            }
         }
         try {
            Thread.sleep(50L);
         } catch (InterruptedException ignored) {
         }
      }
      mc.execute(AutoReport::onTimeout);
   }

   private static void submitReport(ContainerScreen screen, Slot slot) {
      mc.gameMode.handleInventoryMouseClick(screen.getMenu().containerId, slot.index, 0, ClickType.PICKUP, mc.player);
      sendMessage("Report submitted.", null);
      Southside.INSTANCE.getEventBus().unsubscribeClass(AutoReport.class);
   }

   private static void onTimeout() {
      sendMessage("Diamond sword not found in report menu (timeout 2s).", ChatFormatting.RED);
      Southside.INSTANCE.getEventBus().unsubscribeClass(AutoReport.class);
   }

   private static void sendMessage(String message, ChatFormatting color) {
      if (mc.gui == null) {
         return;
      }
      MutableComponent content = Component.literal(message);
      if (color != null) {
         content.setStyle(Style.EMPTY.withColor(color));
      }
      mc.gui.getChat().addMessage(Component.empty().append(ChatUtils.chatPrefix).append(content));
   }
}
