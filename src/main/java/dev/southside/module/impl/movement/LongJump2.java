package dev.southside.module.impl.movement;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.event.PacketDirection;
import dev.southside.event.Stage;
import dev.southside.event.events.EntityUpdateVelocityPostEvent;
import dev.southside.event.events.MotionEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.ChatUtils;
import dev.southside.utils.MinecraftTickTimerUtils;
import dev.southside.utils.network.PacketUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.StatusOnly;

public class LongJump2 extends Module {
   public final Slider timer = new Slider("Timer", 2.0F, 1.0F, 3.0F, 0.05);
   private Phase phase = Phase.STARTING;
   private int jumpTicks;
   private int waitingTicks;
   private boolean cancelNextMove;

   public LongJump2() {
      super(Category.Movement, "LongJump2");
   }

   @Override
   public void onEnable() {
      resetJumpState();
   }

   @Override
   public void onDisable() {
      MinecraftTickTimerUtils.setMultiplier(1.0F);
      resetJumpState();
   }

   @EventHandler
   public void onVelocityUpdated(EntityUpdateVelocityPostEvent event) {
      if (mc.player == null) {
         return;
      }
      if (jumpTicks == 0) {
         mc.player.jumpFromGround();
      } else if (jumpTicks == 1) {
         for (int i = 0; i < 10; i++) {
            PacketUtils.sendPacket(new StatusOnly(true, mc.player.horizontalCollision));
         }
         if (mc.gui != null) {
            mc.gui.getChat().addMessage(Component.empty().append(ChatUtils.chatPrefix).append(Component.literal("321")));
         }
         cancelNextMove = true;
         phase = Phase.WAITING;
      }
      jumpTicks++;
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (mc.player == null) {
         return;
      }
      if (event.getDirection() == PacketDirection.SEND) {
         if (event.getPacket() instanceof ServerboundMovePlayerPacket && cancelNextMove) {
            cancelNextMove = false;
            event.setCancelled(true);
         }
      } else if (event.getPacket() instanceof ClientboundSetEntityMotionPacket velocity
         && velocity.getId() == mc.player.getId() && velocity.getMovement().y < 0) {
         setEnabled(false);
      } else if (event.getPacket() instanceof ClientboundPlayerPositionPacket) {
         phase = Phase.CORRECTED;
      }
   }

   @EventHandler
   public void onMotion(MotionEvent event) {
      if (mc.player == null || event.getPhase() == Stage.POST) {
         return;
      }
      MinecraftTickTimerUtils.setMultiplier(timer.getValue().floatValue());
      event.setPitch(event.getPitch() + (float)(Math.random() * 0.1));
      mc.player.setDeltaMovement(mc.player.getDeltaMovement().add(0.0, 0.42, 0.0));
      if (phase == Phase.CORRECTED) {
         phase = Phase.BOOSTING;
         waitingTicks = 0;
      } else if (phase == Phase.WAITING) {
         mc.player.setDeltaMovement(mc.player.getDeltaMovement().scale(0.0));
         cancelNextMove = true;
         if (++waitingTicks > 20) {
            setEnabled(false);
         }
      }
   }

   private void resetJumpState() {
      phase = Phase.STARTING;
      jumpTicks = 0;
      waitingTicks = 0;
      cancelNextMove = false;
   }

   private enum Phase {
      STARTING, CORRECTED, BOOSTING, WAITING
   }
}
