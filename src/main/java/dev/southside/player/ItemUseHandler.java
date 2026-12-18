package dev.southside.player;

import dev.southside.Southside;
import dev.southside.event.events.InteractItemEvent;
import dev.southside.event.events.ItemUseEvent;
import dev.southside.utils.MinecraftInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult.Fail;
import net.minecraft.world.InteractionResult.Success;
import net.minecraft.world.InteractionResult.SwingSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;

public class ItemUseHandler implements MinecraftInstance {
   public static boolean shouldCancelItemUse() {
      ItemUseEvent itemUseEvent = new ItemUseEvent();
      Southside.INSTANCE.getEventBus().postCancellable(itemUseEvent);
      return itemUseEvent.isCancelled();
   }

   public static void doItemUse() {
      if (!shouldCancelItemUse()) {
         if (!client.gameMode.isDestroying()) {
            client.rightClickDelay = 4;
            if (!client.player.isHandsBusy()) {
               for (InteractionHand hand : InteractionHand.values()) {
                  ItemStack stackInHand = client.player.getItemInHand(hand);
                  if (!stackInHand.isItemEnabled(client.level.enabledFeatures())) {
                     return;
                  }

                  if (client.hitResult != null) {
                     if (client.hitResult.getType().equals(Type.ENTITY)) {
                        EntityHitResult crosshairTarget = (EntityHitResult)client.hitResult;
                        Entity entity = crosshairTarget.getEntity();
                        if (!client.level.getWorldBorder().isWithinBounds(entity.blockPosition())) {
                           return;
                        }

                        InteractionResult actionResult = client.gameMode.interactAt(client.player, entity, crosshairTarget, hand);
                        if (!actionResult.consumesAction()) {
                           actionResult = client.gameMode.interact(client.player, entity, hand);
                        }

                        if (actionResult instanceof Success success) {
                           if (success.swingSource() == SwingSource.CLIENT) {
                              client.player.swing(hand);
                           }

                           return;
                        }
                     }

                     if (client.hitResult.getType().equals(Type.BLOCK)) {
                        BlockHitResult crosshairTarget2 = (BlockHitResult)client.hitResult;
                        int count = stackInHand.getCount();
                        InteractionResult actionResult2 = client.gameMode.useItemOn(client.player, hand, crosshairTarget2);
                        if (actionResult2 instanceof Success success2) {
                           if (success2.swingSource() == SwingSource.CLIENT) {
                              client.player.swing(hand);
                              if (!stackInHand.isEmpty() && (stackInHand.getCount() != count || client.player.hasInfiniteMaterials())) {
                                 client.gameRenderer.itemInHandRenderer.itemUsed(hand);
                              }
                           }

                           return;
                        }

                        if (actionResult2 instanceof Fail) {
                           return;
                        }
                     }
                  }

                  if (!stackInHand.isEmpty()
                     && !shouldCancelInteractItem(hand, stackInHand)
                     && client.gameMode.useItem(client.player, hand) instanceof Success success3) {
                     if (success3.swingSource() == SwingSource.CLIENT) {
                        client.player.swing(hand);
                     }

                     client.gameRenderer.itemInHandRenderer.itemUsed(hand);
                     return;
                  }
               }
            }
         }
      }
   }

   public static boolean shouldCancelInteractItem(InteractionHand hand, ItemStack itemStack) {
      InteractItemEvent interactItemEvent = new InteractItemEvent(hand, itemStack);
      Southside.INSTANCE.getEventBus().postCancellable(interactItemEvent);
      return interactItemEvent.isCancelled();
   }
}
