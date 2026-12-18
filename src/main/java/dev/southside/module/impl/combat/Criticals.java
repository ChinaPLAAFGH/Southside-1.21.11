package dev.southside.module.impl.combat;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import dev.southside.Southside;
import dev.southside.orbit.EventHandler;
import dev.southside.event.Stage;
import dev.southside.event.events.AttackEntityEvent;
import dev.southside.event.events.PlayerTickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.utils.EnchantmentUtil;
import dev.southside.utils.player.MovementUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

public class Criticals extends Module {
   public static final Dropdown mode = new Dropdown("Mode", "Switch", "Switch", "Stuck", "Packet");
   private int previousSlot;
   private int attackCounter;
   private boolean fakeCritReady;

   public Criticals() {
      super(Category.Combat, "Criticals", "idk");
   }

   @EventHandler
   public void onAttackEntity(AttackEntityEvent event) {
      if (mode.getCurrentValue().equalsIgnoreCase("Stuck") && event.phase == Stage.PRE) {
         this.attackCounter++;
         if (this.attackCounter % 2 == 0) {
            this.fakeCritReady = true;
         }
      }
      if (mode.getCurrentValue().equalsIgnoreCase("Switch")) {
         if (event.phase == Stage.PRE) {
            this.switchToSharpnessItem();
         } else if (this.previousSlot != -1) {
            this.restoreSelectedSlot();
         }
      }
   }

   private void switchToSharpnessItem() {
      this.previousSlot = -1;
      InventoryMenu screenHandler = minecraftClient.player.inventoryMenu;
      double bestScore = 0.0;
      int bestSlot = -1;
      for (int screenSlot = 36; screenSlot < 45; screenSlot++) {
         ItemStack stack = screenHandler.getSlot(screenSlot).getItem();
         if (!stack.isEmpty() && minecraftClient.player.getInventory().getSelectedSlot() != screenSlot - 36) {
            double score = 0.0;
            if (stack.isEnchanted()) {
               score += (double)EnchantmentUtil.getLevel(Enchantments.SHARPNESS, stack) * 0.5;
            }
            if (score > bestScore) {
               bestScore = score;
               bestSlot = screenSlot - 36;
            }
         }
      }
      if (bestSlot != -1 && minecraftClient.player.getInventory().getSelectedSlot() != bestSlot) {
         this.previousSlot = minecraftClient.player.getInventory().getSelectedSlot();
         minecraftClient.player.getInventory().setSelectedSlot(bestSlot);
      }
   }

   private void restoreSelectedSlot() {
      minecraftClient.player.getInventory().setSelectedSlot(this.previousSlot);
      int selectedSlot = minecraftClient.player.getInventory().getSelectedSlot();
      if (selectedSlot != minecraftClient.gameMode.carriedIndex) {
         minecraftClient.gameMode.carriedIndex = selectedSlot;
         minecraftClient.gameMode.connection.send(
            new ServerboundSetCarriedItemPacket(minecraftClient.gameMode.carriedIndex)
         );
      }
   }

   @EventHandler
   public void onPlayerTick(PlayerTickEvent event) {
      if (!mode.getCurrentValue().equalsIgnoreCase("Stuck")) {
         return;
      }
      if (KillAura.target != null && Southside.INSTANCE.getModuleManager().getModuleByClass(KillAura.class).canAttackThroughRaycast(KillAura.target)) {
         if (minecraftClient.player.fallDistance > 0.0F && !this.fakeCritReady && minecraftClient.player.getDeltaMovement().y < 0.05) {
            this.holdFallingVelocity();
         } else if (this.fakeCritReady) {
            this.fakeCritReady = false;
         }
         return;
      }
      this.attackCounter = 0;
   }

   private void holdFallingVelocity() {
      if (Minecraft.getInstance() == null || Minecraft.getInstance().player == null || Minecraft.getInstance().level == null) {
         return;
      }
      if (MovementUtils.mc.player.getDeltaMovement() != null
         && !MovementUtils.externalOverride
         && MovementUtils.mc.player != null
         && !MovementUtils.cancelMove) {
         MovementUtils.cancelMove = true;
         MovementUtils.savedVelocity = MovementUtils.mc.player.getDeltaMovement();
         MovementUtils.savedFallDistance = MovementUtils.mc.player.fallDistance;
      }
   }
}
