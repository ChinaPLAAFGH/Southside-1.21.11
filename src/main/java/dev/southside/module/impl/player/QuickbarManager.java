package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.Southside;
import dev.southside.event.Stage;
import dev.southside.event.events.MotionEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.ItemUtil;
import dev.southside.utils.TimerUtil;
import java.util.NoSuchElementException;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;

public class QuickbarManager extends Module {
   private static final int USE_COOLDOWN_TICKS = 5;

   public final Slider swordSlot = new Slider("Sword Slot", 1.0F, 1.0F, 9.0F, 1.0F);
   public final Slider pickaxeSlot = new Slider("Pickaxe Slot", 2.0F, 1.0F, 9.0F, 1.0F);
   public final Slider axeSlot = new Slider("Axe Slot", 3.0F, 1.0F, 9.0F, 1.0F);
   public final Slider shearsSlot = new Slider("Shears Slot", 4.0F, 1.0F, 9.0F, 1.0F);
   public final Slider goldenAppleSlot = new Slider("Golden Apple Slot", 5.0F, 1.0F, 9.0F, 1.0F);
   public final Slider fireballSlot = new Slider("Fireball Slot", 6.0F, 1.0F, 9.0F, 1.0F);
   public final Slider swapDelayMs = new Slider("Swap Delay (ms)", 120.0F, 0.0F, 500.0F, 10.0F);

   private final TimerUtil swapCooldown = new TimerUtil();
   private int useCooldownTicks;
   private AutoOffhand autoOffhand;

   public QuickbarManager() {
      super(Category.Player, "QuickbarManager", "无需打开背包的快捷栏管理");
   }

   @Override
   public void onDisable() {
      useCooldownTicks = 0;
      super.onDisable();
   }

   @EventHandler
   public void onMotion(MotionEvent event) {
      if (event.getPhase() != Stage.PRE || mc.player == null || mc.level == null
         || mc.getConnection() == null || mc.screen != null
         || shouldWaitForItemUse() || isOffhandAppleManaged()) {
         return;
      }
      if (fillHotbarSlot(swordSlot, stack -> dev.southside.utils.ItemKinds.isSword(stack.getItem()), ItemUtil::getSwordAttackDamage)
         || fillHotbarSlot(pickaxeSlot, stack -> dev.southside.utils.ItemKinds.isPickaxe(stack.getItem()), ItemUtil::getToolMiningSpeed)
         || fillHotbarSlot(axeSlot, stack -> stack.getItem() instanceof AxeItem, ItemUtil::getToolMiningSpeed)
         || fillHotbarSlot(shearsSlot, stack -> stack.getItem() instanceof ShearsItem, QuickbarManager::durabilityScore)
         || fillHotbarSlot(goldenAppleSlot, QuickbarManager::isGoldenApple, QuickbarManager::appleScore)) {
         return;
      }
      fillHotbarSlot(fireballSlot, stack -> stack.getItem() == Items.FIRE_CHARGE, ItemStack::getCount);
   }

   private boolean shouldWaitForItemUse() {
      if (mc.player.isUsingItem() || mc.player.swinging || mc.options.keyUse.isDown()) {
         useCooldownTicks = USE_COOLDOWN_TICKS;
         return true;
      }
      if (useCooldownTicks > 0) {
         useCooldownTicks--;
         return true;
      }
      return false;
   }

   private boolean fillHotbarSlot(Slider setting, Predicate<ItemStack> matches, ToDoubleFunction<ItemStack> score) {
      int targetSlot = setting.getValue().intValue() - 1;
      if (targetSlot < 0 || targetSlot >= 9 || matches.test(mc.player.getInventory().getItem(targetSlot))) {
         return false;
      }
      int sourceSlot = findBestSlot(matches, score);
      return sourceSlot != -1 && swapSlots(sourceSlot, targetSlot);
   }

   private int findBestSlot(Predicate<ItemStack> matches, ToDoubleFunction<ItemStack> score) {
      int bestSlot = -1;
      double bestScore = Double.NEGATIVE_INFINITY;
      for (int slot = 0; slot < mc.player.getInventory().getNonEquipmentItems().size(); slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         if (!stack.isEmpty() && matches.test(stack)) {
            double candidateScore = score.applyAsDouble(stack);
            if (candidateScore > bestScore) {
               bestScore = candidateScore;
               bestSlot = slot;
            }
         }
      }
      return bestSlot;
   }

   private boolean swapSlots(int sourceSlot, int targetSlot) {
      if (sourceSlot == targetSlot || targetSlot < 0 || targetSlot >= 9
         || mc.gameMode == null || mc.player.connection == null) {
         return false;
      }
      if (!swapCooldown.hasElapsed(swapDelayMs.getValue().longValue()) || mc.player.wasSprinting) {
         return true;
      }
      if (sourceSlot < 0 || sourceSlot >= mc.player.getInventory().getNonEquipmentItems().size()) {
         return false;
      }
      int handlerSlot = sourceSlot < 9 ? sourceSlot + 36 : sourceSlot;
      int syncId = mc.player.inventoryMenu.containerId;
      mc.gameMode.handleInventoryMouseClick(syncId, handlerSlot, targetSlot, ClickType.SWAP, mc.player);
      mc.player.connection.send(new ServerboundContainerClosePacket(syncId));
      swapCooldown.reset();
      return true;
   }

   private boolean isOffhandAppleManaged() {
      if (autoOffhand == null && Southside.INSTANCE != null) {
         try {
            autoOffhand = Southside.INSTANCE.getModuleManager().getModuleByClass(AutoOffhand.class);
         } catch (NoSuchElementException ignored) {
            return false;
         }
      }
      return autoOffhand != null && autoOffhand.isEnabled() && isGoldenApple(mc.player.getOffhandItem());
   }

   private static boolean isGoldenApple(ItemStack stack) {
      return !stack.isEmpty() && (stack.getItem() == Items.GOLDEN_APPLE || stack.getItem() == Items.ENCHANTED_GOLDEN_APPLE);
   }

   private static double appleScore(ItemStack stack) {
      return stack.getItem() == Items.ENCHANTED_GOLDEN_APPLE ? 1000 + stack.getCount() : stack.getCount();
   }

   private static double durabilityScore(ItemStack stack) {
      if (stack.isEmpty()) {
         return 0.0;
      }
      return stack.isDamageableItem() ? stack.getMaxDamage() - stack.getDamageValue() : stack.getCount();
   }
}
