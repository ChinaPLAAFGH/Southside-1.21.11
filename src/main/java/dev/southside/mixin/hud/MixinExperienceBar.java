package dev.southside.mixin.hud;

import dev.southside.utils.render.Glass;import dev.southside.Southside;
import dev.southside.module.impl.render.HUD;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.contextualbar.ExperienceBarRenderer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ExperienceBarRenderer.class)
public abstract class MixinExperienceBar {
   @Shadow @Final private Minecraft minecraft;
   @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
   private void southside$bar(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
      if (!Southside.INSTANCE.getModuleManager().getModuleByClass(HUD.class).usesCustomHotbar()) return;
      ci.cancel();
      if (minecraft.player.getXpNeededForNextLevel() > 0) {
         int fill = Math.clamp((int)(minecraft.player.experienceProgress * 183), 0, 182);
         int x = graphics.guiWidth() / 2 - 91, y = graphics.guiHeight() - 32;
         NanoVGHelper renderer = NanoVGHelper.INSTANCE;
         renderer.setupAndDraw(true, vg -> {
            Glass.control(vg, x, y, 182.0F, 4.0F, 2.0F, Glass.Style.DARK, 1.0F);
            if (fill > 0) renderer.drawRoundedRect(vg, x, y, fill, 3.0F, 0xFF55CC55, 1.0F);
         });
      }
   }
}
