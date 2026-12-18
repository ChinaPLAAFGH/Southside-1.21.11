package dev.southside.event.events;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.event.Event;
import net.minecraft.client.renderer.block.model.ItemTransform;

public class ItemTransformEvent extends Event {
   public static ItemTransformEvent itemTransformEvent = new ItemTransformEvent();
   public ItemTransform transformation;
   public boolean leftHanded;
   public PoseStack.Pose matrixStack;

   public static ItemTransformEvent getInstance(ItemTransform transformation, boolean leftHanded, PoseStack.Pose matrixStack) {
      itemTransformEvent.setCancelled(false);
      itemTransformEvent.transformation = transformation;
      itemTransformEvent.leftHanded = leftHanded;
      itemTransformEvent.matrixStack = matrixStack;
      return itemTransformEvent;
   }
}
