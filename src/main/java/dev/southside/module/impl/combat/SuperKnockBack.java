package dev.southside.module.impl.combat;

import dev.southside.orbit.EventHandler;
import net.minecraft.world.entity.LivingEntity;
import com.mojang.blaze3d.platform.InputConstants;
import dev.southside.event.events.AttackEntityEvent;
import dev.southside.event.events.PlayerTickEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;

public class SuperKnockBack extends Module {
   private ForwardKeyState forwardKeyState = ForwardKeyState.IDLE;

   public SuperKnockBack() {
      super(Category.Combat, "SuperKnockBack", "More KnockBack");
   }

   @Override
   public void onEnable() {
      this.forwardKeyState = ForwardKeyState.IDLE;
   }

   @Override
   public void onDisable() {
      this.forwardKeyState = ForwardKeyState.IDLE;
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      this.forwardKeyState = ForwardKeyState.IDLE;
   }

   @EventHandler
   public void onAttackEntity(AttackEntityEvent event) {
      if (event.entity instanceof LivingEntity) {
         this.forwardKeyState = ForwardKeyState.RELEASE;
      }
   }

   @EventHandler
   public void onPlayerTick(PlayerTickEvent event) {
      switch (this.forwardKeyState) {
         case RELEASE -> {
            minecraftClient.options.keyUp.setDown(false);
            this.forwardKeyState = ForwardKeyState.RESTORE;
         }
         case RESTORE -> {
            minecraftClient.options.keyUp.setDown(
               InputConstants.isKeyDown(minecraftClient.getWindow(), minecraftClient.options.keyUp.getDefaultKey().getValue())
            );
            this.forwardKeyState = ForwardKeyState.IDLE;
         }
         case IDLE -> { }
      }
   }

   private enum ForwardKeyState {
      IDLE,
      RELEASE,
      RESTORE
   }
}
