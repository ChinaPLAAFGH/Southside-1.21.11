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

package cc.polyfrost.oneconfig.utils;

import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import cc.polyfrost.oneconfig.platform.Platform;
import java.util.ArrayList;

public class InputHandler {
   private final ArrayList<Scissor> blockScissors = new ArrayList<>();
   private double scaleX = 1.0;
   private double scaleY = 1.0;
   private boolean blockDWheel = false;
   private double pendingScroll = 0.0;

   public void scale(double scaleX, double scaleY) {
      this.scaleX = scaleX;
      this.scaleY = scaleY;
   }

   public void resetScale() {
      scaleX = 1.0;
      scaleY = 1.0;
   }

   public double getXScaleFactor() {
      return scaleX;
   }

   public double getYScaleFactor() {
      return scaleY;
   }

   public boolean isAreaHovered(float x, float y, float width, float height, boolean ignoreBlock) {
      float mouseX = mouseX();
      float mouseY = mouseY();
      return (ignoreBlock || blockScissors.size() == 0 || !shouldBlock(mouseX, mouseY))
         && mouseX > x && mouseY > y && mouseX < x + width && mouseY < y + height;
   }

   public boolean isAreaHovered(float x, float y, float width, float height) {
      return isAreaHovered(x, y, width, height, false);
   }

   public boolean isAreaClicked(float x, float y, float width, float height, boolean ignoreBlock) {
      return isAreaHovered(x, y, width, height, ignoreBlock) && isClicked(false);
   }

   public boolean isAreaClicked(float x, float y, float width, float height) {
      return isAreaClicked(x, y, width, height, false);
   }

   public boolean isClicked(boolean ignoreBlock) {
      return GuiUtils.wasMouseDown()
         && !Platform.getMousePlatform().isButtonDown(0)
         && (ignoreBlock || blockScissors.size() == 0 || !shouldBlock(mouseX(), mouseY()));
   }

   public boolean isClicked() {
      return isClicked(false);
   }

   public boolean isMouseDown() {
      return Platform.getMousePlatform().isButtonDown(0);
   }

   public float mouseX() {
      return (float)(Platform.getMousePlatform().getMouseX() / scaleX);
   }

   public float mouseY() {
      return (float)(Platform.getMousePlatform().getMouseY() / scaleY);
   }

   public Scissor blockInputArea(float x, float y, float width, float height) {
      Scissor scissor = new Scissor(x, y, width, height);
      blockScissors.add(scissor);
      return scissor;
   }

   public void blockInputArea(Scissor scissor) {
      blockScissors.add(scissor);
   }

   public Scissor blockAllInput() {
      return blockInputArea(0.0F, 0.0F, 1920.0F, 1080.0F);
   }

   public void stopBlock(Scissor scissor) {
      blockScissors.remove(scissor);
   }

   public void stopBlockingInput() {
      blockScissors.clear();
   }

   public boolean isBlockingInput() {
      return !blockScissors.isEmpty();
   }

   public void addScroll(double scrollDelta) {
      pendingScroll += scrollDelta;
   }

   public double getDWheel(boolean ignoreBlock) {
      double scrollDelta = pendingScroll != 0.0 ? pendingScroll : Platform.getMousePlatform().getDWheel();
      pendingScroll = 0.0;
      return !ignoreBlock && blockDWheel ? 0.0 : scrollDelta;
   }

   public double getDWheel() {
      return getDWheel(false);
   }

   public void blockDWheel() {
      blockDWheel = true;
   }

   public void unblockDWheel() {
      blockDWheel = false;
   }

   private boolean shouldBlock(float x, float y) {
      for (Scissor scissor : blockScissors) {
         if (scissor.isInScissor(x, y)) {
            return true;
         }
      }
      return false;
   }
}
