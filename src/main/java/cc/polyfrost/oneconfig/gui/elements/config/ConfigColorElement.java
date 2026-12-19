/*
 * This file is part of OneConfig.
 * OneConfig - Next Generation Config Library for Minecraft: Java Edition
 * Copyright (C) 2021~2023 Polyfrost.
 *   <https://polyfrost.cc> <https://github.com/Polyfrost/>
 *
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 *   OneConfig is licensed under the terms of version 3 of the GNU Lesser
 * General Public License as published by the Free Software Foundation, AND
 * under the Additional Terms Applicable to OneConfig, as published by Polyfrost,
 * either version 1.0 of the Additional Terms, or (at your option) any later
 * version.
 *
 *   This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 *   You should have received a copy of the GNU Lesser General Public
 * License.  If not, see <https://www.gnu.org/licenses/>. You should
 * have also received a copy of the Additional Terms Applicable
 * to OneConfig, as published by Polyfrost. If not, see
 * <https://polyfrost.cc/legal/oneconfig/additional-terms>
 */

package cc.polyfrost.oneconfig.gui.elements.config;

import dev.southside.utils.render.Glass;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.internal.assets.Images;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.elements.ColorSelector;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.gui.elements.BasicElement;
import dev.southside.utils.ChatUtils;
import cc.polyfrost.oneconfig.utils.RenderTickDelay;
import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public class ConfigColorElement extends BasicOption {
   private final BasicElement element = new BasicElement(64, 32, false);
   private final boolean allowAlpha;
   private ColorSelector colorSelector;
   private boolean open;

   public ConfigColorElement(Field field, Object parent, String name, String description,
                             String category, String subcategory, int size, boolean allowAlpha) {
      super(field, parent, name, description, category, subcategory, size);
      this.allowAlpha = allowAlpha;
   }

   @Override
   public int getHeight() {
      return 32;
   }

   @Override
   public void draw(long nvgContext, int x, int y, InputHandler renderContext) {
      if (OneConfigGui.INSTANCE == null) {
         return;
      }
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      if (!this.isEnabled()) {
         renderer.setAlpha(nvgContext, 0.5F);
      }
      this.element.disable(!this.isEnabled());
      int layoutX = this.size == 1 ? x : x + 512;
      OneColor color;
      try {
         color = (OneColor)this.get();
      } catch (IllegalAccessException ignored) {
         return;
      }

      renderer.drawText(nvgContext, this.name, x, y + 16, this.nameColor, 14.0F, Fonts.defaultFont);
      this.element.update(layoutX + 416, y, renderContext);
      Glass.control(nvgContext, layoutX + 415, y - 1, 64.0F, 32.0F, 12.0F, Glass.Style.DARK, 1.0F);
      Glass.stroke(nvgContext, layoutX + 415, y - 1, 64.0F, 32.0F, 12.0F, 0x4DFFFFFF, 1.5F);
      renderer.drawRoundImage(nvgContext, Images.ALPHA_GRID.filePath, layoutX + 420, y + 4,
         56.0F, 24.0F, 8.0F, this.getClass());
      renderer.drawRoundedRect(nvgContext, layoutX + 420, y + 4, 56.0F, 24.0F, color.getRGB(), 8.0F);
      if (this.element.isClicked() && !this.open) {
         OneColor initialColor = new OneColor(color.getRGB());
         new RenderTickDelay(() -> this.openColorPicker(initialColor, renderContext));
      }

      if (OneConfigGui.INSTANCE.currentColorSelector != this.colorSelector) {
         this.open = false;
      } else if (this.open) {
         try {
            if (!OneConfigGui.INSTANCE.getColor().toJavaColor().equals(((OneColor)this.field.get(this.parent)).toJavaColor())) {
               ((OneColor)this.field.get(this.parent)).setFromOneColor(OneConfigGui.INSTANCE.getColor());
               this.triggerListeners();
            }
         } catch (IllegalAccessException ignored) {
         }
      }
      renderer.setAlpha(nvgContext, 1.0F);
   }

   protected void setColor(OneColor color) {
      try {
         this.set(color);
      } catch (IllegalAccessException ignored) {
         if (Minecraft.getInstance().gui != null) {
            ChatComponent chatHud = Minecraft.getInstance().gui.getChat();
            MutableComponent message = Component.empty().append(ChatUtils.chatPrefix);
            chatHud.addMessage(message.append(Component.literal("?")));
         }
      }
   }

   private void openColorPicker(OneColor color, InputHandler renderContext) {
      this.open = true;
      this.colorSelector = new ColorSelector(color, renderContext.mouseX(), renderContext.mouseY(), this.allowAlpha, renderContext);
      OneConfigGui.INSTANCE.initColorSelector(this.colorSelector);
   }
}
