package dev.southside.module.impl.movement;

import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.Southside;
import dev.southside.event.PacketDirection;
import dev.southside.event.Stage;
import dev.southside.event.events.MotionEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.PlayerTickEvent;
import dev.southside.event.events.Render2DEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.ChatUtils;
import dev.southside.utils.network.PacketUtils;
import dev.southside.utils.player.PlayerUtils;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.types.Rotation;
import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

public class LongJump extends Module {
   private final Object packetLock = new Object();
   private final ArrayDeque<BufferedPacket> bufferedPackets = new ArrayDeque<>();
   private final List<Double> knockbackMagnitudes = new ArrayList<>();
   private boolean intercepting;
   private boolean captureReady;
   private int releasedCount;
   private Rotation rotation;
   private boolean checkInitialMovement;
   private boolean startedWithoutMovement;
   private boolean mouse4WasPressed;
   private boolean mouse5WasPressed;
   private boolean usingFireCharge;
   private int previousHotbarSlot = -1;
   private FireChargeStage fireChargeStage = FireChargeStage.IDLE;
   private int fireChargesBeforeUse;

   public LongJump() {
      super(Category.Movement, "LongJump", "Allows you to jump higher");
   }

   @Override
   public int rotationPriority() {
      return 1;
   }

   @Override
   public void onEnable() {
      resetState();
      if (mc.gui != null) {
         mc.gui.getChat().addMessage(Component.empty().append(ChatUtils.chatPrefix)
            .append(Component.literal("Press Mouse4 Start && Mouse5 to release")));
      }
   }

   @Override
   public void onDisable() {
      flushPackets();
      restoreHotbarSlot();
      finishUsingFireCharge();
      resetState();
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      finishUsingFireCharge();
      resetState();
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (event.getDirection() != PacketDirection.RECEIVE || mc.player == null) {
         return;
      }
      synchronized (packetLock) {
         Packet<?> packet = event.getPacket();
         boolean playerVelocity = packet instanceof ClientboundSetEntityMotionPacket velocity
            && velocity.getId() == mc.player.getId();
         if (!intercepting && !(captureReady && playerVelocity)) {
            return;
         }
         event.setCancelled(true);
         if (packet instanceof ClientboundPlayerPositionPacket) {
            return;
         }
         if (playerVelocity) {
            ClientboundSetEntityMotionPacket velocity = (ClientboundSetEntityMotionPacket)packet;
            double x = velocity.getMovement().x;
            double y = velocity.getMovement().y;
            double z = velocity.getMovement().z;
            knockbackMagnitudes.add(Math.sqrt(x * x + y * y + z * z));
         }
         bufferedPackets.addLast(new BufferedPacket(packet, playerVelocity));
         intercepting = true;
      }
   }

   @EventHandler
   public void onMotion(MotionEvent event) {
      if (mc.player == null) {
         return;
      }
      if (event.getPhase() == Stage.PRE) {
         if (fireChargeStage == FireChargeStage.AIMING) {
            synchronized (packetLock) {
               captureReady = true;
            }
            mc.options.keyJump.setDown(true);
            rotation = startedWithoutMovement
               ? new Rotation(mc.player.getYRot(), 90.0F)
               : new Rotation(mc.player.getYRot() - 180.0F, 88.0F);
            fireChargeStage = FireChargeStage.USING;
         } else if (fireChargeStage == FireChargeStage.USING) {
            fireChargeStage = FireChargeStage.IDLE;
            int slot = findFireChargeSlot();
            if (slot == -1) {
               setEnabled(false);
               return;
            }
            mc.player.getInventory().setSelectedSlot(slot);
            fireChargesBeforeUse = countFireCharges();
            mc.options.keyUse.setDown(true);
            usingFireCharge = true;
         }
      } else if (usingFireCharge) {
         if (countFireCharges() < fireChargesBeforeUse) {
            finishUsingFireCharge();
         } else if (findFireChargeSlot() == -1) {
            finishUsingFireCharge();
            restoreHotbarSlot();
         }
      }
      if (rotation != null) {
         RotationUtils.setRotation(rotation, 0, Southside.INSTANCE.getModuleManager()
            .getModuleByClass(StrafeFix.class).resolveMoveFixMode());
      }
   }

   @EventHandler
   public void onPlayerTick(PlayerTickEvent event) {
      if (mc.player == null) {
         return;
      }
      synchronized (packetLock) {
         captureReady = true;
      }
      if (checkInitialMovement) {
         startedWithoutMovement = !PlayerUtils.isMoving();
         checkInitialMovement = false;
      }
      long window = mc.getWindow().handle();
      boolean mouse4 = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_4) == GLFW.GLFW_PRESS;
      if (mouse4 && !mouse4WasPressed && !usingFireCharge && fireChargeStage == FireChargeStage.IDLE) {
         int slot = findFireChargeSlot();
         if (slot == -1) {
            setEnabled(false);
            return;
         }
         previousHotbarSlot = mc.player.getInventory().getSelectedSlot();
         mc.player.getInventory().setSelectedSlot(slot);
         fireChargeStage = FireChargeStage.AIMING;
      }
      mouse4WasPressed = mouse4;
      boolean mouse5 = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_5) == GLFW.GLFW_PRESS;
      if (mouse5 && !mouse5WasPressed) {
         releaseNextKnockback();
      }
      mouse5WasPressed = mouse5;
   }

   private void releaseNextKnockback() {
      List<Packet<?>> released = new ArrayList<>();
      boolean finished;
      synchronized (packetLock) {
         if (intercepting && releasedCount < knockbackMagnitudes.size()) {
            BufferedPacket queued;
            while ((queued = bufferedPackets.pollFirst()) != null) {
               released.add(queued.packet());
               if (queued.playerVelocity()) {
                  break;
               }
            }
            releasedCount++;
            finished = releasedCount >= knockbackMagnitudes.size();
            if (finished) {
               intercepting = false;
               captureReady = false;
            }
         } else {
            finished = !intercepting;
         }
      }
      released.forEach(PacketUtils::sendOrApplyPacket);
      if (finished) {
         setEnabled(false);
      }
   }

   private void flushPackets() {
      List<Packet<?>> released = new ArrayList<>();
      synchronized (packetLock) {
         intercepting = false;
         captureReady = false;
         BufferedPacket packet;
         while ((packet = bufferedPackets.pollFirst()) != null) {
            released.add(packet.packet());
         }
      }
      released.forEach(PacketUtils::sendOrApplyPacket);
   }

   @EventHandler
   public void onRender(Render2DEvent event) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      renderer.setupAndDraw(true, context -> renderKnockbackHud(renderer, context));
   }

   private void renderKnockbackHud(NanoVGHelper renderer, long context) {
      double strength;
      int count;
      synchronized (packetLock) {
         strength = knockbackMagnitudes.stream().skip(releasedCount).mapToDouble(Double::doubleValue).sum() * 8.0;
         count = knockbackMagnitudes.size();
      }
      String text = String.format("Knockback strength: %.2f (%d)", strength, count);
      double intensity = Math.sqrt(Math.min(strength / 50.0, 1.0));
      int color = Color.HSBtoRGB((float)((1.0 - intensity) * 120.0 / 360.0), 1.0F, 1.0F);
      float width = renderer.getTextWidth(context, text, 10.0F, Fonts.WQY);
      float x = (mc.getWindow().getGuiScaledWidth() - width) / 2.0F;
      float y = mc.getWindow().getGuiScaledHeight() / 2.0F + 50.0F;
      renderer.drawTextWithFormatting(context, text, x, y, color, 10.0F, Fonts.WQY);
   }

   private int findFireChargeSlot() {
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         if (!stack.isEmpty() && stack.is(Items.FIRE_CHARGE)) {
            return slot;
         }
      }
      return -1;
   }

   private int countFireCharges() {
      int count = 0;
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         if (stack.is(Items.FIRE_CHARGE)) {
            count += stack.getCount();
         }
      }
      return count;
   }

   private void restoreHotbarSlot() {
      if (previousHotbarSlot != -1 && mc.player != null) {
         mc.player.getInventory().setSelectedSlot(previousHotbarSlot);
      }
      previousHotbarSlot = -1;
   }

   private void finishUsingFireCharge() {
      mc.options.keyUse.setDown(false);
      mc.options.keyJump.setDown(false);
      rotation = null;
      usingFireCharge = false;
   }

   private void resetState() {
      synchronized (packetLock) {
         bufferedPackets.clear();
         knockbackMagnitudes.clear();
         intercepting = false;
         captureReady = false;
         releasedCount = 0;
      }
      rotation = null;
      fireChargeStage = FireChargeStage.IDLE;
      previousHotbarSlot = -1;
      usingFireCharge = false;
      checkInitialMovement = true;
      startedWithoutMovement = false;
      fireChargesBeforeUse = 0;
      mouse4WasPressed = false;
      mouse5WasPressed = false;
   }

   private record BufferedPacket(Packet<?> packet, boolean playerVelocity) {}

   private enum FireChargeStage {
      IDLE, AIMING, USING
   }
}
