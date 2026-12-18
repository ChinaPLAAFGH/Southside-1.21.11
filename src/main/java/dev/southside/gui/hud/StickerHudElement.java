package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import dev.southside.Southside;
import dev.southside.render.StickerManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.rendertype.RenderType;

public class StickerHudElement extends LayoutHud<StickerManager.StickerRenderInfo> {
   private static final float PREVIEW_SIZE = 64.0F;

   public StickerHudElement() {
      super(0.0F, 0.0F, 0, 1.0F);
   }

   @Override
   public float getHeight(float scale, boolean preview) {
      StickerManager.StickerRenderInfo sticker = layout(preview);
      return (sticker == null ? PREVIEW_SIZE : sticker.height()) * scale;
   }

   @Override
   public float getWidth(float scale, boolean preview) {
      StickerManager.StickerRenderInfo sticker = layout(preview);
      return (sticker == null ? PREVIEW_SIZE : sticker.width()) * scale;
   }

   @Override
   protected StickerManager.StickerRenderInfo buildLayout(boolean preview) {
      StickerManager manager = Southside.INSTANCE.getStickerManager();
      return manager == null ? null : manager.getSelectedRenderInfo();
   }

   @Override
   public void draw(GuiGraphics context, UMatrixStack matrixStack, float x, float y, float scale, boolean preview) {
      StickerManager.StickerRenderInfo sticker = layout(preview);
      if (sticker == null) {
         if (preview) {
            context.fill((int) x, (int) y, (int) (x + PREVIEW_SIZE * scale),
               (int) (y + PREVIEW_SIZE * scale), 0x40FFFFFF);
         }
         return;
      }
      int width = (int) (sticker.width() * scale);
      int height = (int) (sticker.height() * scale);
      context.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, sticker.identifier(),
         (int) x, (int) y, 0.0F, 0.0F, width, height, width, height);
   }
}
