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
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.libs.universal.UMinecraft;
import java.lang.reflect.Field;
import org.lwjgl.glfw.GLFW;

public class ConfigKeyBind extends BasicOption implements IFocusable {
   private final BasicButton button;
   private final boolean[] mouseButtons = new boolean[GLFW.GLFW_MOUSE_BUTTON_LAST + 1];
   private final OneKeyBind recordedKeys = new OneKeyBind();
   private OneConfigGui recordingScreen;

   public ConfigKeyBind(Field field, Object parent, String name, String description,
                        String category, String subcategory, int size) {
      super(field, parent, name, description, category, subcategory, size);
      this.button = new BasicButton(256, 32, "", SVGs.KEYSTROKE, null,
         BasicButton.ALIGNMENT_JUSTIFIED, ColorPalette.SECONDARY);
      this.button.setToggleable(true);
      this.button.setClickAction(this::startRecording);
   }

   @Override
   public void draw(long nvgContext, int x, int y, InputHandler renderContext) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      boolean enabled = this.isEnabled();
      if (!enabled) {
         renderer.setAlpha(nvgContext, 0.5F);
         this.finishUpAndClose();
      } else if (this.hasFocus()) {
         this.pollMouseButtons();
         if (this.recordedKeys.getSize() != 0 && !this.recordedKeys.isActive()) {
            this.applyRecording();
         }
      }
      renderer.drawText(nvgContext, this.name, x, y + 17, this.nameColor, 14.0F, Fonts.defaultFont);
      String text = (this.hasFocus() ? this.recordedKeys : this.getKeyBind()).getDisplay();
      this.button.disable(!enabled);
      this.button.setText(text.isEmpty() ? (this.hasFocus() ? "Recording... (ESC to clear)" : "NONE") : text);
      this.button.draw(nvgContext, x + (this.size != 1 ? 736 : 224), y, renderContext);
      renderer.setAlpha(nvgContext, 1.0F);
   }

   private void startRecording() {
      OneConfigGui screen = OneConfigGui.INSTANCE;
      if (screen == null || !screen.startKeyBindRecording(this)) {
         this.button.setToggled(this.hasFocus());
         return;
      }
      this.recordingScreen = screen;
      this.recordedKeys.clearKeys();
      long window = UMinecraft.getWindowHandle();
      for (int button = GLFW.GLFW_MOUSE_BUTTON_MIDDLE; button < this.mouseButtons.length; button++) {
         this.mouseButtons[button] = GLFW.glfwGetMouseButton(window, button) == GLFW.GLFW_PRESS;
      }
   }

   @Override
   public void onKeyPressed(int keyCode) {
      if (!this.hasFocus()) return;
      if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
         this.recordedKeys.clearKeys();
         this.applyRecording();
      } else if (keyCode != GLFW.GLFW_KEY_UNKNOWN) {
         this.recordedKeys.addKey(keyCode);
      }
   }

   private void applyRecording() {
      // The key handler keeps a reference to this binding, so edit its keys in place.
      OneKeyBind keyBind = this.getKeyBind();
      keyBind.clearKeys();
      keyBind.getKeyBinds().addAll(this.recordedKeys.getKeyBinds());
      this.finishUpAndClose();
   }

   @Override
   public void finishUpAndClose() {
      if (this.recordingScreen == null) return;
      this.recordingScreen.finishKeyBindRecording(this);
      this.recordingScreen = null;
      this.recordedKeys.clearKeys();
      this.button.setToggled(false);
   }

   private OneKeyBind getKeyBind() {
      OneKeyBind keybind = new OneKeyBind();
      try {
         this.field.setAccessible(true);
         keybind = (OneKeyBind)this.get();
      } catch (IllegalAccessException ignored) {
      }
      return keybind;
   }

   private void pollMouseButtons() {
      long window = UMinecraft.getWindowHandle();
      for (int button = GLFW.GLFW_MOUSE_BUTTON_MIDDLE; button < this.mouseButtons.length; button++) {
         boolean pressed = GLFW.glfwGetMouseButton(window, button) == GLFW.GLFW_PRESS;
         if (pressed && !this.mouseButtons[button]) {
            this.recordedKeys.addKey(button, true);
         }
         this.mouseButtons[button] = pressed;
      }
   }

   @Override
   public int getHeight() {
      return 32;
   }

   @Override
   public boolean hasFocus() {
      return this.recordingScreen != null;
   }
}
