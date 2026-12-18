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

package cc.polyfrost.oneconfig.platform.impl;

import cc.polyfrost.oneconfig.libs.universal.UMinecraft;
import cc.polyfrost.oneconfig.platform.MousePlatform;
import dev.southside.mixin.accessors.IMouse;
import dev.southside.mixin.accessors.IScroller;
import cc.polyfrost.oneconfig.libs.universal.UMouse;
import org.lwjgl.glfw.GLFW;

public class MousePlatformImpl implements MousePlatform {
   private double lastScrollValue;

   @Override
   public double getMouseX() {
      return UMouse.Raw.getX();
   }

   @Override
   public double getMouseY() {
      return UMouse.Raw.getY();
   }

   @Override
   public double getDWheel() {
      double cumulativeScroll = ((IScroller)((IMouse)UMinecraft.getMinecraft().mouseHandler).getScroller()).getCumulVertical();
      double scrollDelta = cumulativeScroll - lastScrollValue;
      lastScrollValue = cumulativeScroll;
      return scrollDelta;
   }

   @Override
   public double getMouseDX() {
      return ((IMouse)UMinecraft.getMinecraft().mouseHandler).getCursorDeltaX();
   }

   @Override
   public double getMouseDY() {
      return ((IMouse)UMinecraft.getMinecraft().mouseHandler).getCursorDeltaY();
   }

   @Override
   public int getButtonState(int button) {
      return GLFW.glfwGetMouseButton(UMinecraft.getWindowHandle(), button);
   }

   @Override
   public boolean isButtonDown(int button) {
      return GLFW.glfwGetMouseButton(UMinecraft.getWindowHandle(), button) == GLFW.GLFW_PRESS;
   }
}
