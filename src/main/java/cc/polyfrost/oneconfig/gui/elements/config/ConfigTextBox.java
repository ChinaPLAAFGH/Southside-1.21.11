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

import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.gui.elements.IFocusable;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.renderer.asset.SVG;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.gui.elements.text.TextInputField;
import cc.polyfrost.oneconfig.platform.Platform;
import java.lang.reflect.Field;

public class ConfigTextBox extends BasicOption implements IFocusable {
   private final boolean secure;
   private final boolean multiLine;
   public final TextInputField textField;

   public ConfigTextBox(Field field, Object parent, String name, String description,
                        String category, String subcategory, int size, String placeholder,
                        boolean secure, boolean multiLine) {
      super(field, parent, name, description, category, subcategory, size);
      this.secure = secure;
      this.multiLine = multiLine;
      this.textField = new TextInputField(size != 1 ? 640 : 256, multiLine ? 64 : 32,
         placeholder, multiLine, secure, SVGs.TEXT_INPUT, 12.0F);
   }

   @Override
   public void onMouseClicked(double mouseX, double mouseY, int button) {
      if (this.isEnabled()) {
         this.textField.onClick(button);
         this.commitText();
      }
   }

   @Override
   public void onMouseReleased(double mouseX, double mouseY, int button) {
      if (this.isEnabled()) {
         this.textField.onMouseReleased(button);
         this.commitText();
      }
   }

   @Override
   public void onCharTyped(int character) {
      if (this.isEnabled()) {
         this.textField.charTyped(character);
         this.commitText();
      }
   }

   @Override
   public void onKeyPressed(int keyCode) {
      if (this.isEnabled()) {
         this.textField.keyPressed(keyCode);
         this.commitText();
      }
   }

   private void commitText() {
      try {
         this.set(this.textField.getInput());
      } catch (IllegalAccessException ignored) {
      }
   }

   @Override
   public boolean hasFocus() {
      return this.textField.isToggled();
   }

   @Override
   public int getHeight() {
      return this.multiLine ? this.textField.getHeight() : 32;
   }

   @Override
   protected boolean shouldDrawDescription() {
      return super.shouldDrawDescription() && !this.textField.isToggled();
   }

   @Override
   public void draw(long nvgContext, int x, int y, InputHandler renderContext) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      if (!this.isEnabled()) {
         renderer.setAlpha(nvgContext, 0.5F);
      }
      this.textField.disable(!this.isEnabled());
      renderer.drawText(nvgContext, this.name, x, y + 16, this.nameColor, 14.0F, Fonts.defaultFont);

      try {
         String value = (String)this.get();
         this.textField.setInput(value != null ? value : "");
      } catch (IllegalAccessException ignored) {
      }

      if (this.multiLine && this.textField.getLines() > 2) {
         this.textField.setHeight(64 + 24 * (this.textField.getLines() - 2));
      } else if (this.multiLine) {
         this.textField.setHeight(64);
      }

      this.textField.draw(nvgContext, x + (this.size != 1 ? 352 : 224), y, renderContext);
      if (this.secure) {
         SVG visibilityIcon = this.textField.getPassword() ? SVGs.EYE_OFF : SVGs.EYE;
         boolean hovered = renderContext.isAreaHovered(x + 967, y + 7, 18.0F, 18.0F) && this.isEnabled();
         int iconColor = hovered ? Colors.WHITE : Colors.WHITE_80;
         if (hovered && renderContext.isClicked()) {
            this.textField.setPassword(!this.textField.getPassword());
         }
         if (hovered && Platform.getMousePlatform().isButtonDown(0)) {
            renderer.setAlpha(nvgContext, 0.5F);
         }
         renderer.drawSvg(nvgContext, visibilityIcon, x + 967, y + 7, 18.0F, 18.0F, iconColor);
      }
      renderer.setAlpha(nvgContext, 1.0F);
   }
}
