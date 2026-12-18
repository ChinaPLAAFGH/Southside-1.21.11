package dev.southside.mixin.hud;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.southside.Southside;
import dev.southside.gui.hud.HotbarRenderer;
import dev.southside.module.impl.render.HUD;
import dev.southside.module.impl.render.NoRender;
import dev.southside.module.impl.render.ScoreBoard;
import dev.southside.utils.MinecraftInstance;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Gui.class})
public abstract class MixinInGameHud {
   @Shadow
   @Final
   private static Identifier HOTBAR_ATTACK_INDICATOR_BACKGROUND_SPRITE;
   @Shadow
   @Final
   private static Identifier HOTBAR_ATTACK_INDICATOR_PROGRESS_SPRITE;
   @Shadow
   @Final
   private Minecraft minecraft;
   @Unique
   private HotbarRenderer southside$hotbar;

   @Shadow
   protected abstract void renderSlot(
      GuiGraphics drawContext, int x, int y, DeltaTracker renderTickCounter, Player player, ItemStack stack, int seed
   );

   @Inject(
      method = {"Lnet/minecraft/client/gui/Gui;renderEffects(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   public void onRenderStatusEffectOverlayHead(GuiGraphics drawContext, DeltaTracker renderTickCounter, CallbackInfo callbackInfo) {
      NoRender noRender = Southside.INSTANCE.getModuleManager().getModuleByClass(NoRender.class);
      if (noRender.isEnabled() && noRender.vanillaEffects.getValue()) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/gui/Gui;renderItemHotbar(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   public void onRenderHotbarHead(GuiGraphics drawContext, DeltaTracker renderTickCounter, CallbackInfo callbackInfo) {
      HUD hud = Southside.INSTANCE.getModuleManager().getModuleByClass(HUD.class);
      if (hud.usesCustomHotbar()) {
         if (southside$hotbar == null) {
            southside$hotbar = new HotbarRenderer(HOTBAR_ATTACK_INDICATOR_BACKGROUND_SPRITE, HOTBAR_ATTACK_INDICATOR_PROGRESS_SPRITE);
         }
         Player player = this.getCameraPlayer();
         if (player != null) {
            southside$hotbar.render(drawContext, player, hud.hotbarAnimation.getValue(),
               this.minecraft.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR,
               (x, y, stack, seed) -> this.renderSlot(drawContext, x, y, renderTickCounter, player, stack, seed));
            // NeoForge resets these before the hotbar and each later layer consumes its own height.
            leftHeight += 4;
            rightHeight += 4;
         }
         callbackInfo.cancel();
      }
   }

   @Shadow
   private Player getCameraPlayer() {
      return null;
   }

   @Shadow public int leftHeight;
   @Shadow public int rightHeight;

   @Inject(
      method = {"Lnet/minecraft/client/gui/Gui;renderScoreboardSidebar(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onRenderScoreboardSidebarHead(GuiGraphics drawContext, DeltaTracker delta, CallbackInfo callbackInfo) {
      if (MinecraftInstance.client.level != null) {
         ScoreBoard scoreBoard = Southside.INSTANCE.getModuleManager().getModuleByClass(ScoreBoard.class);
         if (scoreBoard.isEnabled()) {
            callbackInfo.cancel();
         }
      }
   }

   // The level is a separate NeoForge layer, even when a locator/jump bar replaces XP.
   @WrapMethod(method = "renderExperienceLevel")
   private void southside$positionExperienceLevel(GuiGraphics graphics, DeltaTracker delta, Operation<Void> original) {
      if (!Southside.INSTANCE.getModuleManager().getModuleByClass(HUD.class).usesCustomHotbar()) {
         original.call(graphics, delta);
         return;
      }
      var pose = graphics.pose();
      pose.pushMatrix();
      try {
         pose.translate(0.0F, -4.0F);
         original.call(graphics, delta);
      } finally {
         pose.popMatrix();
      }
   }
}
