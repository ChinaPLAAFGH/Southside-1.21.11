package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.event.Stage;
import dev.southside.event.events.AttackEntityEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.event.events.UpdateHeldItemEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.AttackCounter;
import dev.southside.utils.EnchantmentUtil;
import dev.southside.utils.ItemUtil;
import dev.southside.utils.network.PacketUtils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket.ActionType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class AutoTool extends Module {
   public final Switch autoWeapon = new Switch("AutoWeapon", false);
   public final Switch shieldBreak = new Switch("ShieldBreak", false);
   public final Switch maceOnFall = new Switch("Mace on Fall", true);
   public final Slider maceFallDistance = new Slider("Mace Fall Distance", 4, 2, 10, 1);
   public final Switch checkGoldenAxe = new Switch("Check Golden Axe", true);
   public final Switch spoofItem = new Switch("Spoof Item", true);
   public final Slider returnDelay = new Slider("Return Delay", 2, 0, 10, 1);

   private int previousSlot = -1;
   private int currentToolSlot = -1;
   private int returnDelayTicks;
   private boolean shieldBreakPerformed;
   private boolean shieldBreakPacketSent;
   private boolean miningToolSwitched;

   public AutoTool() {
      super(Category.Player, "AutoTool", "自动打胶");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      hideIf(maceOnFall.getLabel(), () -> !autoWeapon.getValue());
      hideIf(maceFallDistance.getLabel(), () -> !autoWeapon.getValue() || !maceOnFall.getValue());
   }

   public void switchAutoWeapon() {
      if (!autoWeapon.getValue() || mc.player == null || shouldKeepHeldItem(mc.player.getMainHandItem())) {
         return;
      }
      if (maceOnFall.getValue() && mc.player.fallDistance > maceFallDistance.getValue().floatValue()) {
         int maceSlot = findMaceSlot();
         if (maceSlot != -1) {
            mc.player.getInventory().setSelectedSlot(maceSlot);
            return;
         }
      }
      int weaponSlot = findBestWeaponSlot();
      if (weaponSlot != -1) {
         mc.player.getInventory().setSelectedSlot(weaponSlot);
      }
   }

   private int findMaceSlot() {
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         if (!stack.isEmpty() && stack.getItem() instanceof MaceItem) {
            return slot;
         }
      }
      return -1;
   }

   private int findBestWeaponSlot() {
      int bestSlot = -1;
      float bestScore = -1.0F;
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         if (stack.isEmpty()) {
            continue;
         }
         float score;
         if (dev.southside.utils.ItemKinds.isSword(stack.getItem())) {
            score = ItemUtil.getSwordAttackDamage(stack);
         } else if (stack.getItem() instanceof AxeItem && !isOneHitItem(stack) && ItemUtil.isSharpness8To49Axe(stack)) {
            score = getAxeDamage(stack);
         } else {
            continue;
         }
         if (score > bestScore) {
            bestScore = score;
            bestSlot = slot;
         }
      }
      return bestSlot;
   }

   private int findBestAxeSlot() {
      int bestSlot = -1;
      float bestScore = 0.0F;
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         if (stack.getItem() instanceof AxeItem) {
            float score = getAxeDamage(stack);
            if (!(bestScore > score)) {
               bestScore = score;
               bestSlot = slot;
            }
         }
      }
      return bestSlot;
   }

   private float getAxeDamage(ItemStack stack) {
      float damage = 0.0F;
      if (ItemUtil.isSharpness8To49Axe(stack)) {
         double baseDamage = mc.player.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)
            ? mc.player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) : 0.0;
         damage = (float)stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
            .compute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, baseDamage, EquipmentSlot.MAINHAND);
      }
      int sharpness = EnchantmentUtil.getLevel(Enchantments.SHARPNESS, stack);
      return sharpness > 0 ? damage + 1.25F * sharpness : damage;
   }

   private int findBestToolSlot(BlockState blockState) {
      int bestSlot = -1;
      float bestSpeed = 1.0F;
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         if (stack.isEmpty() || checkGoldenAxe.getValue() && isOneHitItem(stack)) {
            continue;
         }
         float speed = stack.getDestroySpeed(blockState);
         if (speed > bestSpeed) {
            bestSpeed = speed;
            bestSlot = slot;
         }
      }
      return bestSlot;
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (mc.player == null || mc.level == null) {
         return;
      }
      if (shieldBreak.getValue() && shieldBreakPerformed && shieldBreakPacketSent) {
         restorePreviousSlot();
         previousSlot = -1;
         shieldBreakPerformed = false;
         shieldBreakPacketSent = false;
      }
      if (mc.gameMode != null && mc.gameMode.isDestroying()) {
         if (!(mc.hitResult instanceof BlockHitResult hit)) {
            return;
         }
         if (!miningToolSwitched) {
            previousSlot = mc.player.getInventory().getSelectedSlot();
            miningToolSwitched = true;
            returnDelayTicks = 0;
         }
         int toolSlot = findBestToolSlot(mc.level.getBlockState(hit.getBlockPos()));
         if (toolSlot != -1 && toolSlot != currentToolSlot) {
            currentToolSlot = toolSlot;
            mc.player.getInventory().setSelectedSlot(toolSlot);
         }
      } else if (miningToolSwitched && ++returnDelayTicks >= returnDelay.getValue().intValue()) {
         restorePreviousSlot();
         previousSlot = -1;
         currentToolSlot = -1;
         returnDelayTicks = 0;
         miningToolSwitched = false;
      }
   }

   private void restorePreviousSlot() {
      if (previousSlot != -1) {
         mc.player.getInventory().setSelectedSlot(previousSlot);
      }
   }

   @EventHandler
   public void onAttackEntity(AttackEntityEvent event) {
      if (mc.player == null || mc.gameMode == null || event.phase != Stage.PRE) {
         return;
      }
      if (shieldBreak.getValue()) {
         int axeSlot = findBestAxeSlot();
         if (event.entity instanceof Player target && isShieldBlocking(target) && axeSlot != -1) {
            currentToolSlot = axeSlot;
         }
         if (currentToolSlot != -1 && currentToolSlot == axeSlot) {
            previousSlot = mc.player.getInventory().getSelectedSlot();
            mc.player.getInventory().setSelectedSlot(currentToolSlot);
         }
         if (axeSlot != -1 && mc.player.getMainHandItem() == mc.player.getInventory().getItem(axeSlot)) {
            event.setCancelled(true);
            if (!performShieldBreak(event)) {
               return;
            }
         }
      }
      if (event.entity instanceof Player) {
         switchAutoWeapon();
      }
   }

   private boolean performShieldBreak(AttackEntityEvent event) {
      for (int attack = 0; attack < 2; attack++) {
         if (mc.missTime > 0) {
            return false;
         }
         if (mc.hitResult == null) {
            if (mc.gameMode.hasMissTime()) {
               mc.missTime = 10;
            }
            return false;
         }
         mc.gameMode.ensureHasSentCarriedItem();
         PacketUtils.sendPacket(ServerboundInteractPacket.createAttackPacket(event.entity, mc.player.isShiftKeyDown()));
         mc.player.attack(event.entity);
         mc.player.resetAttackStrengthTicker();
         mc.player.swing(InteractionHand.MAIN_HAND);
         AttackCounter.instance.recordAttack();
         shieldBreakPerformed = true;
      }
      return true;
   }

   @EventHandler
   public void onUpdateHeldItem(UpdateHeldItemEvent event) {
      if (mc.player != null && spoofItem.getValue() && event.getHand() == InteractionHand.MAIN_HAND
         && miningToolSwitched && previousSlot != -1) {
         ItemStack stack = mc.player.getInventory().getItem(previousSlot);
         if (!stack.isEmpty()) {
            event.setItemStack(stack);
         }
      }
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (mc.player != null && shieldBreak.getValue()
         && event.getPacket() instanceof ServerboundInteractPacket packet && packet.action.getType() == ActionType.ATTACK) {
         int axeSlot = findBestAxeSlot();
         if (axeSlot != -1 && mc.player.getMainHandItem() == mc.player.getInventory().getItem(axeSlot)) {
            shieldBreakPacketSent = true;
         }
      }
   }

   private static boolean isShieldBlocking(Player player) {
      return player.isBlocking()
         && (player.getMainHandItem().getItem() instanceof ShieldItem || player.getOffhandItem().getItem() instanceof ShieldItem);
   }

   private static boolean isOneHitItem(ItemStack stack) {
      return !stack.isEmpty() && (stack.getHoverName().getString().contains("一刀")
         || stack.getComponents() != null && stack.getComponents().toString().contains("一刀")
         || stack.getItem() == Items.GOLDEN_AXE && EnchantmentUtil.getLevel(Enchantments.SHARPNESS, stack) > 100);
   }

   private static boolean shouldKeepHeldItem(ItemStack stack) {
      return !stack.isEmpty() && (stack.getItem() == Items.END_CRYSTAL
         || stack.getItem() == Items.ENCHANTED_GOLDEN_APPLE || isOneHitItem(stack)
         || stack.getItem() == Items.SLIME_BALL && !stack.has(DataComponents.CUSTOM_NAME));
   }
}
