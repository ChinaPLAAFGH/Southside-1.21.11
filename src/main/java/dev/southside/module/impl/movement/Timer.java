package dev.southside.module.impl.movement;

import dev.southside.Southside;
import dev.southside.event.Stage;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.TickEvent;
import dev.southside.render.ProgressBarOverlay;
import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.utils.MinecraftTickTimerUtils;
import org.lwjgl.glfw.GLFW;

public class Timer extends Module {
   public final Slider timerSpeed = new Slider("Timer Speed", 1.6F, 1.0F, 5.0F, 0.1F);
   public final Slider ticks = new Slider("Ticks", 8, 1, 20, 1);
   public final Switch showText = new Switch("ProgressBar", true);
   public final Switch autoHide = new Switch("Auto Hide", false);
   private float balance;
   private ProgressBarOverlay.ProgressHandle progressHandle;

   private void cancelProgressBar() {
      if (this.progressHandle != null) {
         this.progressHandle.cancel();
         this.progressHandle = null;
      }
   }

   public Timer() {
      super(Category.Movement, "Timer", "Allows you to speed up or slow down time");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      this.hideIf(this.autoHide.getLabel(), () -> !this.showText.getValue());
   }

   @Override
   public void onDisable() {
      this.balance = 0.0F;
      MinecraftTickTimerUtils.setMultiplier(1.0F);
      this.cancelProgressBar();
      super.onDisable();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (mc.player == null || mc.level == null) {
         this.balance = 0.0F;
         MinecraftTickTimerUtils.setMultiplier(1.0F);
         return;
      }

      if (event.getState() == Stage.PRE) {
         boolean isMoving = Module.minecraftClient.options.keyUp.isDown()
            || Module.minecraftClient.options.keyDown.isDown()
            || Module.minecraftClient.options.keyLeft.isDown()
            || Module.minecraftClient.options.keyRight.isDown();
         boolean onGround = Module.minecraftClient.player.onGround();

         if (GLFW.glfwGetMouseButton(Module.minecraftClient.getWindow().handle(), GLFW.GLFW_MOUSE_BUTTON_4) == GLFW.GLFW_PRESS
            && this.balance > 0.1F) {
            float timer = this.timerSpeed.getValue().floatValue();
            if (this.balance >= timer - 1.0F) {
               MinecraftTickTimerUtils.setMultiplier(timer);
               this.balance -= timer - 1.0F;
            } else {
               MinecraftTickTimerUtils.setMultiplier(1.0F);
            }
         } else if (this.balance < this.ticks.getValue().doubleValue()) {
            float chargingMultiplier = !isMoving && onGround ? 0.8F : 0.96F;
            MinecraftTickTimerUtils.setMultiplier(chargingMultiplier);
            this.balance += 1.0F - chargingMultiplier;
         } else {
            MinecraftTickTimerUtils.setMultiplier(1.0F);
         }

         this.balance = (float)Math.max(0.0, Math.min(this.balance, this.ticks.getValue().doubleValue()));
      }

      this.updateProgressBar();
   }

   private void updateProgressBar() {
      if (!this.showText.getValue()) {
         this.cancelProgressBar();
         return;
      }

      float ratio = (float)(this.balance / this.ticks.getValue().doubleValue());
      ratio = Math.max(0.0F, Math.min(1.0F, ratio));
      int percent = Math.round(ratio * 100.0F);
      if (this.autoHide.getValue() && percent >= 100) {
         this.cancelProgressBar();
         return;
      }

      ProgressBarOverlay overlay = Southside.INSTANCE.getProgressBarOverlay();
      if (overlay == null) {
         return;
      }

      int totalSteps = Math.max(1, this.ticks.getValue().intValue() * 1000);
      if (this.progressHandle == null || !this.progressHandle.isActive()) {
         this.progressHandle = overlay.show(totalSteps, "Timer");
      }
      this.progressHandle.update((int)(ratio * totalSteps));
   }
}
