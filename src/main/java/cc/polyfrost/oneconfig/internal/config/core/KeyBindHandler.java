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

package cc.polyfrost.oneconfig.internal.config.core;

import dev.southside.orbit.EventHandler;
import dev.southside.event.events.KeyInputEvent;
import dev.southside.event.events.MouseButtonEvent;
import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.Field;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public class KeyBindHandler {
   public static final KeyBindHandler INSTANCE = new KeyBindHandler();
   private final ConcurrentHashMap<FieldBinding, OneKeyBind> keyBinds = new ConcurrentHashMap<>();

   public static boolean isPhysicallyPressed(KeyMapping binding) {
      InputConstants.Key key = InputConstants.getKey(binding.saveString());
      long window = Minecraft.getInstance().getWindow().handle();
      int code = key.getValue();
      if (key.getType() == InputConstants.Type.MOUSE) {
         return code >= 0 && code <= GLFW.GLFW_MOUSE_BUTTON_LAST
            && GLFW.glfwGetMouseButton(window, code) == GLFW.GLFW_PRESS;
      }
      if (key.getType() == InputConstants.Type.KEYSYM) {
         return code >= GLFW.GLFW_KEY_SPACE && code <= GLFW.GLFW_KEY_LAST
            && GLFW.glfwGetKey(window, code) == GLFW.GLFW_PRESS;
      }
      return binding.isDown();
   }

   public void addKeyBind(Field field, Object receiver, OneKeyBind keybind) {
      this.keyBinds.put(new FieldBinding(field, receiver), keybind);
   }

   @EventHandler
   public void onMouseButton(MouseButtonEvent event) {
      if (event.getAction() == 1) {
         this.triggerHeldBindings();
      }
   }

   public void reInitKeyBinds() {
      for (FieldBinding binding : this.keyBinds.keySet()) {
         if (binding.owner != null) {
            try {
               this.keyBinds.put(binding, (OneKeyBind)binding.field.get(binding.owner));
            } catch (IllegalAccessException ignored) {
            }
         }
      }
   }

   public void clearKeyBinds() {
      this.keyBinds.clear();
   }

   @EventHandler
   public void onKeyPressed(KeyInputEvent event) {
      this.triggerHeldBindings();
   }

   private void triggerHeldBindings() {
      for (OneKeyBind keybind : this.keyBinds.values()) {
         if (keybind.isActive()) {
            keybind.run();
         }
      }
   }

   private static final class FieldBinding {
      private final Field field;
      private final Object owner;

      private FieldBinding(Field field, Object receiver) {
         this.field = field;
         this.owner = receiver;
      }
   }
}
