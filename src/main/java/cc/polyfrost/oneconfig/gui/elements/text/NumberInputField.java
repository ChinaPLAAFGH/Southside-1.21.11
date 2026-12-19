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

package cc.polyfrost.oneconfig.gui.elements.text;

import dev.southside.utils.render.Glass;
import cc.polyfrost.oneconfig.gui.animations.ColorAnimation;
import cc.polyfrost.oneconfig.gui.elements.BasicElement;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;

public class NumberInputField extends TextInputField {
   private final BasicElement upArrow = new BasicElement(12, 14, false);
   private final BasicElement downArrow = new BasicElement(12, 14, false);
   private final ColorAnimation colorTop = new ColorAnimation(ColorPalette.SECONDARY);
   private final ColorAnimation colorBottom = new ColorAnimation(ColorPalette.SECONDARY);
   private float min;
   private float max;
   private float step;
   private float current;

   public NumberInputField(int width, int height, float defaultValue, float min, float max, float step) {
      super(width - 16, height, true, "");
      super.onlyNums = true;
      this.min = min;
      this.max = max;
      this.step = step;
      setCurrentValue(defaultValue);
   }

   @Override
   public void draw(long vg, float x, float y, InputHandler inputHandler) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      super.errored = false;
      if (disabled) {
         renderer.setAlpha(vg, 0.5F);
      }
      Glass.control(vg, x + (float)width + 4.0F, y, 12.0F, 28.0F, 6.0F, Glass.Style.DARK, 1.0F);
      upArrow.disable(disabled);
      downArrow.disable(disabled);
      upArrow.update(x + (float)width + 4.0F, y, inputHandler);
      downArrow.update(x + (float)width + 4.0F, y + 14.0F, inputHandler);

      try {
         current = Float.parseFloat(input);
      } catch (NumberFormatException exception) {
         super.errored = true;
      }

      if (!(current < min) && !(current > max)) {
         upArrow.disable(false);
         downArrow.disable(false);
      } else {
         super.errored = true;
      }

      if (upArrow.isClicked()) {
         current = current + step;
         if (current > max) {
            current = max;
         }
         setCurrentValue(current);
      }
      if (downArrow.isClicked()) {
         current = current - step;
         if (current < min) {
            current = min;
         }
         setCurrentValue(current);
      }

      if (current >= max && !disabled) {
         renderer.setAlpha(vg, 0.3F);
         upArrow.disable(true);
      }
      renderer.drawRoundedRectVaried(
         vg, x + (float)width + 4.0F, y, 12.0F, 14.0F,
         colorTop.getColor(upArrow.isHovered(), upArrow.isPressed()), 6.0F, 6.0F, 0.0F, 0.0F
      );
      renderer.drawSvg(vg, SVGs.CHEVRON_UP, x + (float)width + 5.0F, y + 2.0F, 10.0F, 10.0F);
      if (current >= max && !disabled) {
         renderer.setAlpha(vg, 1.0F);
      }

      if (current <= min && !disabled) {
         renderer.setAlpha(vg, 0.3F);
         downArrow.disable(true);
      }
      renderer.drawRoundedRectVaried(
         vg, x + (float)width + 4.0F, y + 14.0F, 12.0F, 14.0F,
         colorBottom.getColor(downArrow.isHovered(), downArrow.isPressed()), 0.0F, 0.0F, 6.0F, 6.0F
      );
      renderer.drawSvg(vg, SVGs.CHEVRON_DOWN, x + (float)width + 5.0F, y + 15.0F, 10.0F, 10.0F);
      if (!disabled) {
         renderer.setAlpha(vg, 1.0F);
      }

      try {
         super.draw(vg, x, y - 2.0F, inputHandler);
      } catch (Exception exception) {
         setCurrentValue(current);
         super.caretPos = 0;
         super.prevCaret = 0;
      }
      if (disabled) {
         renderer.setAlpha(vg, 1.0F);
      }
   }

   public float getCurrentValue() {
      return current;
   }

   public void setCurrentValue(float value) {
      if (value == (float)(int)value) {
         input = String.format("%d", (int)value);
      } else if (value * 10.0F == (float)(int)(value * 10.0F)) {
         input = String.format("%.1f", value);
      } else {
         input = String.format("%.2f", value);
      }
   }

   @Override
   public void onClose() {
      try {
         if (current < min) {
            current = min;
         }
         float difference = current - max;
         if (difference > 0.0F || Float.isNaN(difference)) {
            current = max;
         }
         setCurrentValue(current);
      } catch (Exception ignored) {
      }
   }

   public void setMin(float min) {
      this.min = min;
   }

   public void setMax(float max) {
      this.max = max;
   }

   public void setStep(float step) {
      this.step = step;
   }

   public boolean arrowsClicked() {
      return upArrow.isClicked() || downArrow.isClicked();
   }
}
