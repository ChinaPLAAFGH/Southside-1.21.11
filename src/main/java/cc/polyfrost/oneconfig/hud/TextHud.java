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
import cc.polyfrost.oneconfig.internal.hud.HudCore;
import cc.polyfrost.oneconfig.events.EventManager;
import dev.southside.event.Stage;
import dev.southside.event.events.TickEvent;
import dev.southside.orbit.EventHandler;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.renderer.TextRenderer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

public abstract class TextHud extends BasicHud {
   protected transient List<String> lines = new ArrayList<>();
   public Color color = new Color("Text Color", new OneColor(255, 255, 255));
   public Dropdown textType = new Dropdown("Text Type", new String[]{"No Shadow", "Shadow", "Full Shadow"}, "", 1, 0);

   public TextHud(
      float x, float y, float scale, boolean background, boolean rounded, float cornerRadius,
      float paddingX, float paddingY, OneColor bgColor, boolean border, float borderSize, OneColor borderColor
   ) {
      super(x, y, scale, background, rounded, cornerRadius, paddingX, paddingY, bgColor, border, borderSize, borderColor);
      EventManager.INSTANCE.register(new TickHandler());
   }

   public TextHud(int x, int y) {
      super(x, y);
      EventManager.INSTANCE.register(new TickHandler());
   }

   public TextHud() {
      this(0, 0);
   }

   protected abstract void getLines(List<String> lines, boolean example);

   protected void getLinesFrequent(List<String> lines, boolean example) {
   }

   @Override
   public void draw(GuiGraphics context, UMatrixStack matrices, float x, float y, float scale, boolean example) {
      if (lines != null && lines.size() != 0) {
         float lineY = y;
         for (String line : lines) {
            drawLine(line, x, lineY, scale);
            lineY += 12.0F * scale;
         }
      }
   }

   protected void drawLine(String line, float x, float y, float scale) {
      TextRenderer.drawScaledString(line, x, y, color.getValue().getRGB(), TextRenderer.TextType.toType(textType.getValue()), scale);
   }

   protected float getLineWidth(String line, float scale) {
      return Platform.getGLPlatform().getStringWidth(line) * scale;
   }

   @Override
   public void preRender(boolean example) {
      getLinesFrequent(lines, example);
   }

   @Override
   public float getWidth(float scale, boolean example) {
      if (lines == null) {
         return 0.0F;
      }

      float width = 0.0F;
      for (String line : lines) {
         width = Math.max(width, getLineWidth(line, scale));
      }
      return width;
   }

   @Override
   public float getHeight(float scale, boolean example) {
      return lines == null ? 0.0F : (lines.size() * 12 - 4) * scale;
   }

   @Override
   public boolean shouldDrawBackground() {
      return super.shouldDrawBackground() && lines != null && lines.size() > 0;
   }

   private class TickHandler {
      @EventHandler
      public void onTick(TickEvent event) {
         if (event.getState() == Stage.PRE && TextHud.this.isEnabled()) {
            lines.clear();
            getLines(lines, HudCore.editing);
         }
      }
   }
}
