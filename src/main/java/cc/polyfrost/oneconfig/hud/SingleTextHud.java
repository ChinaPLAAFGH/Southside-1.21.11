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
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.config.options.impl.Text;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.renderer.TextRenderer;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

public abstract class SingleTextHud extends TextHud {
   public Switch brackets = new Switch("Brackets", false);
   public Color bracketsColor = new Color("Brackets Color", new OneColor(-1));
   public Text title = new Text("Title", "", false, false, "", 1, "");
   protected Dropdown titleLocation;

   public SingleTextHud(
      String title, boolean enabled, float x, float y, float scale, boolean background, boolean rounded,
      float cornerRadius, float paddingX, float paddingY, OneColor bgColor, boolean border, float borderSize, OneColor borderColor
   ) {
      super(x, y, scale, background, rounded, cornerRadius, paddingX, paddingY, bgColor, border, borderSize, borderColor);
      this.titleLocation = new Dropdown("Title Location", new String[]{"Left", "Right"}, "", 1, 0);
      this.title.setValue(title);
   }

   public SingleTextHud(String title, boolean enabled) {
      this(title, enabled, 0.0F, 0.0F, 1.0F, true, false, 2.0F, 5.0F, 5.0F, new OneColor(0, 0, 0, 120), false, 2.0F, new OneColor(0, 0, 0));
   }

   protected abstract String getText();

   protected String getTextFrequent() {
      return null;
   }

   @Override
   protected void getLines(List<String> lines, boolean example) {
      lines.add(getCompleteText(getText()));
   }

   @Override
   protected void getLinesFrequent(List<String> lines, boolean example) {
      String text = getTextFrequent();
      if (text != null) {
         lines.clear();
         lines.add(getCompleteText(text));
      }
   }

   @Override
   public void draw(GuiGraphics context, UMatrixStack matrices, float x, float y, float scale, boolean example) {
      float textX = x;
      if (brackets.getValue()) {
         drawLine("[", x, y, bracketsColor.getValue(), scale);
         textX = x + getLineWidth("[", scale);
      }

      drawLine(lines.get(0), textX, y, scale);
      if (brackets.getValue()) {
         textX += getLineWidth(lines.get(0), scale);
         drawLine("]", textX, y, bracketsColor.getValue(), scale);
      }
   }

   protected void drawLine(String line, float x, float y, OneColor color, float scale) {
      TextRenderer.drawScaledString(line, x, y, color.getRGB(), TextRenderer.TextType.toType(textType.getValue()), scale);
   }

   protected final String getCompleteText(String text) {
      boolean hasTitle = !title.getValue().trim().isEmpty();
      StringBuilder completeText = new StringBuilder();
      if (hasTitle && titleLocation.getValue() == 0) {
         completeText.append(title.getValue()).append(": ");
      }

      completeText.append(text);
      if (hasTitle && titleLocation.getValue() == 1) {
         completeText.append(" ").append(title);
      }
      return completeText.toString();
   }

   @Override
   public float getWidth(float scale, boolean example) {
      if (lines == null) {
         return 0.0F;
      }
      return !brackets.getValue() ? getLineWidth(lines.get(0), scale) : getLineWidth("[" + lines.get(0) + "]", scale);
   }
}
