package dev.southside.module.impl.movement;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.Southside;
import dev.southside.event.PacketDirection;
import dev.southside.event.Stage;
import dev.southside.event.events.InteractItemEvent;
import dev.southside.event.events.ItemUseEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.PlayerSlowdownEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.event.events.UpdateFoVEvent;
import dev.southside.manager.PacketOrderManager;
import dev.southside.manager.ServerPacketManager;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.world.Scaffold;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.ItemUseUtil;
import dev.southside.utils.misc.BlinkUtils;
import dev.southside.utils.network.PacketUtils;
import dev.southside.utils.player.PlayerUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.HitResult.Type;

public class NoSlow extends Module {
   public static boolean holding;
   public final Switch old = new Switch("Old", false);
   public final Switch bowNoSlow = new Switch("BowNoSlow", true);
   public final Switch useBlink = new Switch("Use Blink", true);
   private boolean flushPending;
   private boolean skipNext;
   private boolean swapPending;
   private int lagTicks;
   private boolean bypassPrimed;
   private boolean holdingPackets;

   public NoSlow() {
      super(Category.Movement, "NoSlow", "666这个入开挂了，使用不减速。。");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      addDependency(useBlink.getLabel(), old.getLabel());
      hideIf(bowNoSlow.getLabel(), old::getValue);
      addListener(old.getLabel(), this::resetState);
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (old.getValue() || mc.player == null || skipNext || event.getDirection() != PacketDirection.SEND) {
         return;
      }
      if (event.getPacket() instanceof ServerboundPlayerActionPacket action
         && action.getAction() == Action.RELEASE_USE_ITEM && holding) {
         flushPending = true;
      } else if (event.getPacket() instanceof ServerboundUseItemPacket interact) {
         ItemStack stack = mc.player.getItemInHand(interact.getHand());
         if (ItemUseUtil.isChargedCrossbow(stack) || isStewFood(stack)) {
            return;
         }
         ItemUseAnimation useAction = stack.getUseAnimation();
         if (!shouldApplyNoSlow(useAction)) {
            return;
         }
         holding = true;
         if (!ItemUseUtil.hasUsableBothHands() && (useAction == ItemUseAnimation.EAT || useAction == ItemUseAnimation.DRINK)) {
            event.setCancelled(true);
            swapHands();
            swapPending = true;
            InteractionHand useHand = interact.getHand() == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            // This replaces the cancelled interaction, so retain its allocated sequence and rotation.
            PacketUtils.sendPacketNoEvent(new ServerboundUseItemPacket(
               useHand, interact.getSequence(), interact.getYRot(), interact.getXRot()
            ));
         }
         ServerPacketManager.setup();
      }
   }

   @EventHandler
   public void onItemUse(ItemUseEvent event) {
      if (!old.getValue() && mc.hitResult != null && mc.hitResult.getType() != Type.MISS) {
         skipNext = true;
      }
   }

   @EventHandler
   public void onSlowdown(PlayerSlowdownEvent event) {
      if (mc.player == null) {
         return;
      }
      if (!old.getValue()) {
         if (holding && !skipNext && !isStewFood(mc.player.getUseItem())
            && shouldApplyNoSlow(mc.player.getUseItem().getUseAnimation())) {
            event.setCancelled(true);
            mc.player.setSprinting(true);
         }
         return;
      }
      if (mc.player.getTicksUsingItem() % 3 == 0 || isUsingBow()) {
         bypassPrimed = false;
      } else if (!bypassPrimed) {
         bypassPrimed = true;
      } else {
         event.setCancelled(true);
         mc.player.setSprinting(true);
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (old.getValue() || mc.player == null || event.getState() == Stage.POST) {
         return;
      }
      skipNext = false;
      if (flushPending) {
         flushQueuedPackets();
         flushPending = false;
      }
      int holdLimit = ItemUseUtil.isRangedUseAction(mc.player.getUseItem().getUseAnimation()) ? 35 : 32;
      if (holding && ServerPacketManager.deSyncing && ServerPacketManager.deSyncTick >= holdLimit) {
         flushPending = true;
         mc.options.keyUse.setDown(false);
      }
      if (swapPending && !holding && !mc.player.isUsingItem() && !ServerPacketManager.deSyncing) {
         restoreHands();
      }
   }

   @EventHandler
   public void onInteractItem(InteractItemEvent event) {
      if (old.getValue() || mc.player == null || mc.level == null || event.getHand() != InteractionHand.MAIN_HAND
         || isConsumableStack(event.getItemStack()) || !isConsumableStack(mc.player.getOffhandItem())) {
         return;
      }
      if (event.getItemStack().is(Items.FIRE_CHARGE)) {
         skipNext = true;
         return;
      }
      InteractionResult result = event.getItemStack().copy().getItem().use(mc.level, mc.player, InteractionHand.MAIN_HAND);
      if (result instanceof InteractionResult.Success) {
         skipNext = true;
      } else {
         event.setCancelled(true);
      }
   }

   @EventHandler
   public void onUpdate(RotationEvent event) {
      if (!old.getValue()) {
         if (holding && Southside.INSTANCE.getModuleManager().getModuleByClass(Scaffold.class).isEnabled()) {
            ServerPacketManager.reset();
            holding = false;
         }
         return;
      }
      if (mc.player == null || mc.level == null || !useBlink.getValue()) {
         releasePackets();
         return;
      }
      if (holdingPackets && !BlinkUtils.blinking) {
         holdingPackets = false;
         lagTicks = 0;
      }
      if (holdingPackets) {
         lagTicks++;
      }
      if (mc.player.getTicksUsingItem() > 16 && !isUsingBow() && BlinkUtils.startLag()) {
         holdingPackets = true;
         lagTicks = mc.player.getTicksUsingItem();
         mc.options.keyUse.setDown(false);
      }
      if (holdingPackets && lagTicks >= 32) {
         releasePackets();
      }
   }

   @EventHandler
   public void onFov(UpdateFoVEvent event) {
      if (old.getValue() && mc.player != null && PlayerUtils.isMoving() && mc.player.isUsingItem()) {
         event.setFovMultiplier(1.0F);
      }
   }

   @Override
   public void onDisable() {
      resetState();
   }

   private void resetState() {
      releasePackets();
      bypassPrimed = false;
      if (holding || swapPending) {
         flushQueuedPackets();
      }
      skipNext = false;
      flushPending = false;
   }

   private void flushQueuedPackets() {
      ServerPacketManager.reset();
      restoreHands();
      holding = false;
   }

   private void restoreHands() {
      if (swapPending) {
         swapHands();
         swapPending = false;
      }
   }

   private void swapHands() {
      PacketUtils.sendPacketNoEvent(new ServerboundPlayerActionPacket(Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN));
      PacketOrderManager.swap = true;
   }

   private boolean shouldApplyNoSlow(ItemUseAnimation action) {
      return switch (action) {
         case EAT, DRINK, SPEAR -> true;
         case BOW, CROSSBOW -> bowNoSlow.getValue();
         default -> false;
      };
   }

   private static boolean isConsumableStack(ItemStack stack) {
      return switch (stack.getUseAnimation()) {
         case EAT, DRINK, SPEAR, BOW, CROSSBOW -> true;
         default -> false;
      };
   }

   private static boolean isStewFood(ItemStack stack) {
      return stack.is(Items.MUSHROOM_STEW) || stack.is(Items.RABBIT_STEW)
         || stack.is(Items.BEETROOT_SOUP) || stack.is(Items.SUSPICIOUS_STEW);
   }

   private boolean isUsingBow() {
      return mc.player.getUseItem().getItem() instanceof BowItem
         || mc.player.getUseItem().getItem() instanceof CrossbowItem;
   }

   private void releasePackets() {
      if (holdingPackets) {
         BlinkUtils.reset();
         holdingPackets = false;
      }
      lagTicks = 0;
   }
}
