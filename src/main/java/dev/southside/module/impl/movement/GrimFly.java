package dev.southside.module.impl.movement;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.event.PacketDirection;
import dev.southside.event.Stage;
import dev.southside.event.events.MotionEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.Render2DEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.manager.ServerPacketManager;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.network.PacketUtils;
import java.util.Locale;
import java.util.concurrent.LinkedBlockingQueue;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.phys.Vec3;

public class GrimFly extends Module {
   public final Dropdown mode = new Dropdown("Mode", new String[]{"1平", "2随意", "3一直"}, "Mode", 1, 0);
   public final Switch velocityHUD = new Switch("Velocity HUD", "Velocity HUD", true);
   public final Switch selectMaxVelocity = new Switch("Select Max Velocity", "Select Max Velocity", false);
   public int tickCounter;
   private final LinkedBlockingQueue<Packet<?>> pendingPings = new LinkedBlockingQueue<>();
   private boolean shouldFly;
   private boolean reachedPeak;
   private double peakY;
   private boolean wasCustomHeightMode;
   private boolean jumpWasPressed;
   private boolean sneakWasPressed;
   private boolean waitingForDescent;
   private double maxJumpY;
   private boolean risingPhase;

   public GrimFly() {
      super(Category.Movement, "GrimFly", "Grim CNMBBB");
   }

   @Override
   public void onEnable() {
      resetState();
   }

   @Override
   public void onDisable() {
      flushPendingPackets();
      resetState();
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      resetState();
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (mc.player == null || event.getDirection() != PacketDirection.RECEIVE || event.isCancelled()) {
         return;
      }
      if (event.getPacket() instanceof ClientboundPingPacket) {
         event.setCancelled(true);
         pendingPings.add(event.getPacket());
      } else if (event.getPacket() instanceof ClientboundPlayerPositionPacket correction) {
         if (mode.isMode("2随意") && !reachedPeak) {
            peakY = PositionMoveRotation.calculateAbsolute(PositionMoveRotation.of(mc.player), correction.change(), correction.relatives()).position().y;
            reachedPeak = true;
         }
         flushPendingPackets();
      }
   }

   private void flushPendingPackets() {
      Packet<?> packet;
      while ((packet = pendingPings.poll()) != null) {
         if (!ServerPacketManager.queuePacket(packet)) {
            PacketUtils.sendOrQueuePacket(packet);
         }
      }
   }

   @EventHandler
   public void onRender(Render2DEvent event) {
      if (mc.player == null || !velocityHUD.getValue()) {
         return;
      }
      Vec3 velocity = mc.player.getDeltaMovement();
      String text = String.format(Locale.US, "x: %.3f y: %.3f z: %.3f", velocity.x, velocity.y, velocity.z);
      int x = (mc.getWindow().getGuiScaledWidth() - mc.font.width(text)) / 2;
      int y = mc.getWindow().getGuiScaledHeight() / 2 + 30;
      event.getDrawContext().drawString(mc.font, text, x, y, 0xFFFFFF, true);
   }

   @EventHandler
   public void onMotion(MotionEvent event) {
      if (mc.player == null || mc.getConnection() == null || event.getPhase() == Stage.POST) {
         return;
      }
      boolean customHeight = mode.isMode("2随意");
      if (customHeight && !wasCustomHeightMode) {
         resetHeightTracking();
      }
      switch (mode.getCurrentValue()) {
         case "1平" -> {
            if (Math.abs(mc.player.getY() % 1.0 - 0.24919) < 1.0E-4) {
               shouldFly = true;
            }
         }
         case "2随意" -> updateCustomHeight();
         case "3一直" -> shouldFly = true;
      }
      if (mc.options.keyShift.isDown()) {
         shouldFly = false;
      }
      wasCustomHeightMode = customHeight;
      if (++tickCounter % 2 == 0 && shouldFly) {
         mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, Action.START_FALL_FLYING));
      }
   }

   private void updateCustomHeight() {
      boolean jumpPressed = mc.options.keyJump.isDown();
      boolean sneakPressed = mc.options.keyShift.isDown();
      double playerY = mc.player.getY();
      if (selectMaxVelocity.getValue()) {
         if (jumpPressed && !jumpWasPressed) {
            maxJumpY = playerY;
            risingPhase = false;
         }
         if (jumpPressed) {
            if (!risingPhase && Math.abs(mc.player.getDeltaMovement().y) >= 0.4) {
               risingPhase = true;
            }
            if (risingPhase) {
               maxJumpY = Math.max(maxJumpY, playerY);
               if (playerY > peakY) {
                  peakY = playerY;
                  reachedPeak = true;
               }
            }
         }
         if (!jumpPressed && jumpWasPressed && risingPhase) {
            waitingForDescent = true;
         }
         if (waitingForDescent) {
            maxJumpY = Math.max(maxJumpY, playerY);
            if (mc.player.getDeltaMovement().y <= 0.0) {
               peakY = maxJumpY;
               reachedPeak = true;
               waitingForDescent = false;
            }
         }
      } else if (jumpPressed && playerY > peakY || !jumpPressed && jumpWasPressed) {
         peakY = playerY;
         reachedPeak = true;
      }
      if (!sneakPressed && sneakWasPressed) {
         peakY = playerY;
         reachedPeak = true;
         waitingForDescent = false;
      }
      shouldFly = jumpPressed || reachedPeak && !waitingForDescent && playerY <= peakY;
      jumpWasPressed = jumpPressed;
      sneakWasPressed = sneakPressed;
   }

   private void resetState() {
      shouldFly = false;
      tickCounter = 0;
      wasCustomHeightMode = false;
      resetHeightTracking();
   }

   private void resetHeightTracking() {
      reachedPeak = false;
      peakY = 0.0;
      jumpWasPressed = false;
      sneakWasPressed = false;
      waitingForDescent = false;
      maxJumpY = 0.0;
      risingPhase = false;
   }
}
