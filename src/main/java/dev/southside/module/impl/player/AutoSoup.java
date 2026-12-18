package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.event.events.RotationAppliedEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.ElapsedTimer;
import dev.southside.utils.ItemUtil;
import dev.southside.utils.network.PacketUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult.Success;
import net.minecraft.world.InteractionResult.SwingSource;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class AutoSoup extends Module {
   public final Slider health = new Slider("Health", 15, 0, 20, 1);
   public final Slider minDelay = new Slider("Min Delay", 300, 0, 1000, 1);
   public final Slider maxDelay = new Slider("Max Delay", 500, 0, 1000, 1);
   public final Switch autoRefill = new Switch("Auto Refill", false);

   private final ElapsedTimer useTimer = new ElapsedTimer();
   private final ElapsedTimer refillTimer = new ElapsedTimer();

   public AutoSoup() {
      super(Category.Player, "AutoSoup", "自动喝汤");
   }

   @EventHandler
   public void onRotationApplied(RotationAppliedEvent event) {
      if (mc.player == null || mc.gameMode == null) {
         return;
      }
      if (autoRefill.getValue() && !mc.player.wasSprinting && refillTimer.hasElapsed(50L)) {
         refillHotbar();
         refillTimer.reset();
      }
      if (useTimer.hasElapsed(randomDelay()) && mc.player.tickCount > 10 && mc.player.getHealth() < health.getValue().floatValue()) {
         int soupSlot = findSoupSlot();
         if (soupSlot != -1) {
            consumeSoup(soupSlot);
         }
         useTimer.reset();
      }
   }

   private void consumeSoup(int soupSlot) {
      int previousSlot = mc.player.getInventory().getSelectedSlot();
      mc.player.getInventory().setSelectedSlot(soupSlot);
      try {
         if (mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND) instanceof Success success
            && success.swingSource() == SwingSource.CLIENT) {
            PacketUtils.sendPacket(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
         }
         ItemStack remaining = mc.player.getInventory().getItem(soupSlot);
         if (remaining.getItem() == Items.BOWL || remaining.getItem() == Items.MUSHROOM_STEW) {
            mc.getConnection().send(new ServerboundPlayerActionPacket(Action.DROP_ITEM, BlockPos.ZERO, Direction.DOWN));
            mc.player.getInventory().setItem(soupSlot, ItemStack.EMPTY);
         }
      } finally {
         mc.player.getInventory().setSelectedSlot(previousSlot);
         mc.gameMode.ensureHasSentCarriedItem();
      }
   }

   private void refillHotbar() {
      int sourceSlot = ItemUtil.findItemInSlots(9, 36, Items.MUSHROOM_STEW);
      if (sourceSlot == -1) {
         return;
      }
      for (int slot = 0; slot < 9; slot++) {
         if (mc.player.getInventory().getItem(slot).isEmpty()) {
            mc.gameMode.handleInventoryMouseClick(0, sourceSlot, slot, ClickType.SWAP, mc.player);
            return;
         }
      }
   }

   private int findSoupSlot() {
      for (int slot = 0; slot < 9; slot++) {
         if (mc.player.getInventory().getItem(slot).getItem() == Items.MUSHROOM_STEW) {
            return slot;
         }
      }
      return -1;
   }

   private long randomDelay() {
      double minimum = minDelay.getValue().doubleValue();
      double maximum = maxDelay.getValue().doubleValue();
      return (long)(minimum + Math.random() * (maximum - minimum));
   }
}
