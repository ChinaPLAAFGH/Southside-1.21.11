package dev.southside.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.southside.Southside;
import dev.southside.module.ModuleManager;
import dev.southside.module.impl.render.LineBreakFormatter;
import dev.southside.module.impl.render.NameTags;
import dev.southside.module.impl.render.NoRender;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import dev.southside.mixininterfaces.EntityRenderStateAccessor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({EntityRenderer.class})
public abstract class MixinEntityRenderer<T extends Entity, S extends EntityRenderState> {
   @Shadow
   @Final
   protected EntityRenderDispatcher entityRenderDispatcher;

   @Inject(
      method = {"Lnet/minecraft/client/renderer/entity/EntityRenderer;submitNameTag(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onRenderLabelIfPresentHead(S state, PoseStack matrices, net.minecraft.client.renderer.SubmitNodeCollector collector, net.minecraft.client.renderer.state.CameraRenderState camera, CallbackInfo callbackInfo) {
      ModuleManager moduleManager = Southside.INSTANCE.getModuleManager();
      Entity entity = null;
      if (state instanceof EntityRenderStateAccessor accessor) {
         entity = accessor.getEntity();
      }

      NoRender noRender = moduleManager.getModuleByClass(NoRender.class);
      if (entity instanceof ArmorStand && noRender.isEnabled() && noRender.noArmorStands.getValue()) {
         callbackInfo.cancel();
         return;
      }

      NameTags nameTags = moduleManager.getModuleByClass(NameTags.class);
      if (nameTags.isEnabled() && nameTags.hideVanillaName.getValue() && entity instanceof Player) {
         callbackInfo.cancel();
         return;
      }

      LineBreakFormatter formatter = moduleManager.getModuleByClass(LineBreakFormatter.class);
      if (formatter.renderNameLabel(state, state.nameTag, matrices, collector, state.lightCoords)) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/renderer/entity/EntityRenderer;extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V"},
      at = {@At("TAIL")}
   )
   private void onUpdateRenderStateTail(T entity, S state, float tickDelta, CallbackInfo callbackInfo) {
      if (state instanceof EntityRenderStateAccessor accessor) {
         accessor.setEntity(entity);
      }
   }
}
