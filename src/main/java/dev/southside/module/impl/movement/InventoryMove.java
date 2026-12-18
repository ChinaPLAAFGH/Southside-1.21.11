package dev.southside.module.impl.movement;

import dev.southside.event.PacketDirection;
import dev.southside.event.Stage;
import dev.southside.event.events.MotionEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.SetScreenEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.player.InvManager;
import dev.southside.orbit.EventHandler;
import cc.polyfrost.oneconfig.internal.config.core.KeyBindHandler;
import dev.southside.utils.misc.TimerUtil;
import dev.southside.utils.network.PacketUtils;
import java.util.concurrent.LinkedBlockingQueue;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.world.entity.player.Input;

public class InventoryMove extends Module {
   private final LinkedBlockingQueue<Packet<?>> clickQueue = new LinkedBlockingQueue<>();
   private final TimerUtil screenCloseTimer = new TimerUtil();
   private final TimerUtil sprintRestoreTimer = new TimerUtil();
   private boolean inHandledScreen;
   private boolean closeIntercepted;
   private boolean closePending;
   private boolean interceptInputPackets;
   private boolean wasSprintingOnClose;
   private boolean sprintKeyHeldOnClose;

   public InventoryMove() {
      super(Category.Movement, "InventoryMove", "在物品栏中移动");
   }

   @Override
   public void onEnable() {
      resetInventoryState();
   }

   @Override
   public void onDisable() {
      flushClickQueue();
      resetInventoryState();
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      resetInventoryState();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (mc.player != null && mc.screen instanceof AbstractContainerScreen<?>) {
         updateKey(mc.options.keyUp);
         updateKey(mc.options.keyDown);
         updateKey(mc.options.keyLeft);
         updateKey(mc.options.keyRight);
         updateKey(mc.options.keyJump);
         updateKey(mc.options.keySprint);
         updateKey(mc.options.keyUse);
      }
   }

   @EventHandler(priority = 200)
   public void onMotion(MotionEvent event) {
      if (mc.screen == null || mc.screen instanceof ChatScreen) {
         return;
      }
      if (event.getPhase() == Stage.PRE) {
         boolean handledScreen = mc.screen instanceof AbstractContainerScreen<?>;
         if (inHandledScreen && !handledScreen) {
            inHandledScreen = false;
            interceptInputPackets = false;
         }
         if (handledScreen) {
            inHandledScreen = true;
            closeIntercepted = true;
            interceptInputPackets = true;
         }
      } else if (event.getPhase() == Stage.POST && closeIntercepted && closePending
         && screenCloseTimer.hasElapsedMillis(100L)) {
         closePending = false;
         closeIntercepted = false;
         mc.setScreen(null);
         sendEmptyPlayerInput();
         flushClickQueue();
         resetInventoryState();
      }
   }

   @EventHandler
   public void onSetScreen(SetScreenEvent event) {
      if (mc.player != null && mc.screen instanceof AbstractContainerScreen<?>
         && closeIntercepted && event.screen == null) {
         sprintKeyHeldOnClose = KeyBindHandler.isPhysicallyPressed(mc.options.keySprint);
         wasSprintingOnClose = mc.player.isSprinting() || sprintKeyHeldOnClose;
         mc.player.setSprinting(false);
         mc.options.keySprint.setDown(false);
         mc.options.keyUse.setDown(false);
         event.setCancelled(true);
         screenCloseTimer.reset();
         closePending = true;
      }
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (event.getDirection() != PacketDirection.SEND || InvManager.isSilentClickInProgress()) {
         return;
      }
      Packet<?> packet = event.getPacket();
      if (inHandledScreen && (packet instanceof ServerboundContainerClickPacket || packet instanceof ServerboundContainerClosePacket)) {
         event.setCancelled(true);
         clickQueue.add(packet);
      } else if (interceptInputPackets && packet instanceof ServerboundPlayerInputPacket inputPacket) {
         Input input = inputPacket.input();
         event.setCancelled(true);
         PacketUtils.sendPacketNoEvent(new ServerboundPlayerInputPacket(
            new Input(false, false, false, false, input.jump(), input.shift(), input.sprint())));
      }
   }

   private void flushClickQueue() {
      sendEmptyPlayerInput();
      boolean closedScreen = false;
      Packet<?> packet;
      while ((packet = clickQueue.poll()) != null) {
         if (packet instanceof ServerboundContainerClosePacket) {
            sendEmptyPlayerInput();
            closedScreen = true;
         }
         PacketUtils.sendPacketNoEvent(packet);
      }
      if (closedScreen && wasSprintingOnClose && mc.player != null
         && sprintRestoreTimer.hasElapsedMillis(50L)) {
         sprintRestoreTimer.reset();
         if (canRestoreSprint()) {
            mc.player.setSprinting(true);
         }
         if (sprintKeyHeldOnClose) {
            mc.options.keySprint.setDown(true);
         }
      }
      interceptInputPackets = false;
      updateKey(mc.options.keyUse);
   }

   private boolean canRestoreSprint() {
      return mc.player != null && !mc.player.isShiftKeyDown() && !mc.player.isUsingItem()
         && !mc.player.horizontalCollision && mc.player.input.getMoveVector().y > 0.0F
         && KeyBindHandler.isPhysicallyPressed(mc.options.keyUp);
   }

   private void sendEmptyPlayerInput() {
      PacketUtils.sendPacketNoEvent(new ServerboundPlayerInputPacket(
         new Input(false, false, false, false, false, false, false)));
   }

   private void updateKey(KeyMapping binding) {
      binding.setDown(KeyBindHandler.isPhysicallyPressed(binding));
   }

   private void resetInventoryState() {
      inHandledScreen = false;
      closeIntercepted = false;
      closePending = false;
      interceptInputPackets = false;
      wasSprintingOnClose = false;
      sprintKeyHeldOnClose = false;
      sprintRestoreTimer.reset();
      screenCloseTimer.reset();
      clickQueue.clear();
   }
}
