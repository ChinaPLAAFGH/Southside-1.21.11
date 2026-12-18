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

package cc.polyfrost.oneconfig.utils.gui;

import cc.polyfrost.oneconfig.gui.GuiPause;
import cc.polyfrost.oneconfig.libs.universal.UScreen;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import net.minecraft.client.gui.GuiGraphics;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import org.jetbrains.annotations.NotNull;

public abstract class OneUIScreen extends UScreen implements GuiPause, BlurScreen {
   private final boolean useMinecraftScale;
   private final InputHandler inputHandler = new InputHandler();

   public OneUIScreen(boolean useMinecraftScale, boolean restoreGuiOnClose) {
      super(restoreGuiOnClose);
      this.useMinecraftScale = useMinecraftScale;
   }

   public OneUIScreen(boolean useMinecraftScale) {
      this(useMinecraftScale, false);
   }

   public OneUIScreen() {
      this(false, false);
   }

   @Override
   public final void onDrawScreen(@NotNull UMatrixStack matrices, GuiGraphics context, int mouseX, int mouseY, float partialTicks) {
      super.onDrawScreen(matrices, context, mouseX, mouseY, partialTicks);
      if (useMinecraftScale) {
         inputHandler.scale((double)UResolution.getScaleFactor(), (double)UResolution.getScaleFactor());
      }
      NanoVGHelper.INSTANCE.setupAndDraw(useMinecraftScale, vg -> draw(vg, inputHandler));
   }

   public abstract void draw(long vg, InputHandler inputHandler);

   protected final InputHandler getInputHandler() {
      return inputHandler;
   }

   @Override
   public void onMouseScrolled(double amount) {
      inputHandler.addScroll(amount * 40.0);
   }

   @Override
   public boolean hasBackgroundBlur() {
      return false;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
