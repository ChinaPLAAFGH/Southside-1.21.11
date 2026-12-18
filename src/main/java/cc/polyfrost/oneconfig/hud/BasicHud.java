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

package cc.polyfrost.oneconfig.hud;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.options.impl.Color;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import net.minecraft.client.gui.GuiGraphics;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;

public abstract class BasicHud extends Hud {
   public Switch background = new Switch("Background", "If the background of the HUD is enabled.", false);
   public Switch rounded = new Switch("Rounded corners", "If the background has rounded corners.", false);
   public Switch border = new Switch("Outline/border", "If the hud has an outline.", false);
   public Color bgColor = new Color("Background color:", "The color of the background.", new OneColor("#00000000"));
   public Color borderColor = new Color("Border color:", "The color of the border.", new OneColor("#00000000"));
   public Slider cornerRadius = new Slider("Corner radius:", 0.0F, 10.0F, "The corner radius of the background.", false, 0);
   public Slider borderSize = new Slider("Border thickness:", 0.0F, 10.0F, "The thickness of the outline.", false, 0);
   public Slider paddingX = new Slider("X-Padding", 0.0F, 10.0F, "The horizontal padding of the HUD.", false, 0);
   public Slider paddingY = new Slider("Y-Padding", 0.0F, 10.0F, "The vertical padding of the HUD.", false, 0);
   protected float defaultPaddingX;
   protected float defaultPaddingY;

   public BasicHud(
      float x, float y, float scale, boolean background, boolean rounded, float cornerRadius,
      float paddingX, float paddingY, OneColor bgColor, boolean border, float borderSize, OneColor borderColor
   ) {
      super(x, y, scale);
      this.background.setValue(background);
      this.rounded.setValue(rounded);
      this.cornerRadius.setValue(cornerRadius);
      this.paddingX.setValue(paddingX);
      this.paddingY.setValue(paddingY);
      this.bgColor.setValue(bgColor);
      this.border.setValue(border);
      this.borderSize.setValue(borderSize);
      this.borderColor.setValue(borderColor);
      position.getValue().setSize(getWidth(scale, true) + paddingX * scale * 2.0F, getHeight(scale, true) + paddingY * scale * 2.0F);
      defaultPaddingX = paddingX;
      defaultPaddingY = paddingY;
   }

   public BasicHud(float x, float y) {
      this(x, y, 1.0F, true, false, 2.0F, 5.0F, 5.0F, new OneColor(0, 0, 0, 120), false, 2.0F, new OneColor(0, 0, 0));
   }

   @Override
   public void drawAll(GuiGraphics context, UMatrixStack matrices, boolean example) {
      if (example || shouldShow()) {
         preRender(example);
         position.getValue().setSize(
            getWidth(scale.getValue().floatValue(), example) + paddingX.getValue().floatValue() * scale.getValue().floatValue() * 2.0F,
            getHeight(scale.getValue().floatValue(), example) + paddingY.getValue().floatValue() * scale.getValue().floatValue() * 2.0F
         );
         if (shouldDrawBackground() && background.getValue()) {
            drawBackground(
               position.getValue().getX(), position.getValue().getY(),
               position.getValue().getWidth(), position.getValue().getHeight(), scale.getValue().floatValue()
            );
         }

         draw(
            context, matrices,
            position.getValue().getX() + paddingX.getValue().floatValue() * scale.getValue().floatValue(),
            position.getValue().getY() + paddingY.getValue().floatValue() * scale.getValue().floatValue(),
            scale.getValue().floatValue(), example
         );
      }
   }

   @Override
   public void resetPosition() {
      paddingX.setValue(defaultPaddingX);
      paddingY.setValue(defaultPaddingY);
      super.resetPosition();
   }

   @Override
   public void setScale(float scale, boolean example) {
      this.scale.setValue(scale);
      position.getValue().updateSizePosition(
         getWidth(scale, example) + paddingX.getValue().floatValue() * scale * 2.0F,
         getHeight(scale, example) + paddingY.getValue().floatValue() * scale * 2.0F
      );
   }

   public boolean shouldDrawBackground() {
      return true;
   }

   public void drawBackground(float x, float y, float width, float height, float scale) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      renderer.setupAndDraw(true, vg -> {
         if (rounded.getValue()) {
            renderer.drawRoundedRect(vg, x, y, width, height, bgColor.getValue().getRGB(), cornerRadius.getValue().floatValue() * scale);
            if (border.getValue()) {
               renderer.drawHollowRoundRect(
                  vg,
                  x - borderSize.getValue().floatValue() * scale,
                  y - borderSize.getValue().floatValue() * scale,
                  width + borderSize.getValue().floatValue() * scale,
                  height + borderSize.getValue().floatValue() * scale,
                  borderColor.getValue().getRGB(),
                  cornerRadius.getValue().floatValue() * scale,
                  borderSize.getValue().floatValue() * scale
               );
            }
         } else {
            renderer.drawRect(vg, x, y, width, height, bgColor.getValue().getRGB());
            if (border.getValue()) {
               float borderX = x - borderSize.getValue().floatValue() * scale;
               float borderY = y - borderSize.getValue().floatValue() * scale;
               float borderWidth = width + borderSize.getValue().floatValue() * scale;
               float borderHeight = height + borderSize.getValue().floatValue() * scale;
               int color = borderColor.getValue().getRGB();
               float thickness = borderSize.getValue().floatValue() * scale;
               renderer.drawHollowRoundRect(vg, borderX, borderY, borderWidth, borderHeight, color, 0.0F, thickness);
            }
         }
      });
   }
}
