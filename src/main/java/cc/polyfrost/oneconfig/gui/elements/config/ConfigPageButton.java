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
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.gui.animations.ColorAnimation;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.gui.pages.ModConfigPage;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.pages.Page;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.platform.Platform;
import java.lang.reflect.Field;

public class ConfigPageButton extends BasicOption {
   public final Page page;
   public final String description;
   private final ColorAnimation backgroundColor = new ColorAnimation(ColorPalette.SECONDARY);

   public ConfigPageButton(
      Field field, Object parent, String name, String description, String category, String subcategory, OptionPage settings
   ) {
      super(field, parent, name, "", category, subcategory, 2);
      this.description = description;
      this.page = new ModConfigPage(settings);
   }

   public ConfigPageButton(
      Field field, Object parent, String name, String description, String category, String subcategory, Page page
   ) {
      super(field, parent, name, "", category, subcategory, 2);
      this.description = description;
      this.page = page;
   }

   @Override
   public int getHeight() {
      return this.description.isEmpty() ? 64 : 96;
   }

   @Override
   public void draw(long context, int x, int y, InputHandler input) {
      int height = this.description.isEmpty() ? 64 : 96;
      boolean hovered = input.isAreaHovered((float)(x - 16), (float)y, 1024.0F, (float)height) && this.isEnabled();
      boolean clicked = hovered && input.isClicked();
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      if (!this.isEnabled()) {
         renderer.setAlpha(context, 0.5F);
      }
      boolean pressed = hovered && Platform.getMousePlatform().isButtonDown(0);
      Glass.panel(context, (float)(x - 16), (float)y, 1024.0F, (float)height, 20.0F,
              (hovered || pressed) ? Glass.Style.ACCENT : Glass.Style.DARK, 1.0F, hovered ? 10.0F : 0.0F);
      renderer.drawText(context, this.name, (float)(x + 10), (float)(y + 32), Colors.WHITE_90, 24.0F, Fonts.defaultFont);
      if (!this.description.isEmpty()) {
         renderer.drawText(context, this.description, (float)(x + 10), (float)(y + 70), Colors.WHITE_90, 14.0F, Fonts.defaultFont);
      }
      renderer.drawSvg(context, SVGs.CARET_RIGHT, (float)x + 981.0F, (float)y + (this.description.isEmpty() ? 20.0F : 36.0F), 13.0F, 22.0F);
      if (clicked) {
         OneConfigGui.INSTANCE.openPage(this.page);
      }
      renderer.setAlpha(context, 1.0F);
   }
}
