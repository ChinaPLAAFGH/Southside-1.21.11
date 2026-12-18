package dev.southside.event.events;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.event.Event;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;

public class ItemEntityRenderEvent extends Event {
   private static final ItemEntityRenderEvent INSTANCE = new ItemEntityRenderEvent();

   public ItemEntityRenderState renderState;
   public PoseStack matrixStack;
   public SubmitNodeCollector vertexConsumerProvider;
   public int light;

   public static ItemEntityRenderEvent prepare(
      ItemEntityRenderState renderState, PoseStack matrixStack,
      SubmitNodeCollector vertexConsumerProvider, int light
   ) {
      INSTANCE.setCancelled(false);
      INSTANCE.renderState = renderState;
      INSTANCE.matrixStack = matrixStack;
      INSTANCE.vertexConsumerProvider = vertexConsumerProvider;
      INSTANCE.light = light;
      return INSTANCE;
   }
}
