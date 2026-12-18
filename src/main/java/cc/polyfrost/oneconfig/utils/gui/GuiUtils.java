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

import cc.polyfrost.oneconfig.libs.universal.UScreen;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.utils.TickDelay;
import cc.polyfrost.oneconfig.events.EventManager;
import dev.southside.event.Stage;
import cc.polyfrost.oneconfig.events.event.RenderEvent;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import dev.southside.orbit.EventHandler;
import java.util.Deque;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedDeque;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;

public final class GuiUtils {
   private static long time = -1L;
   private static long deltaTime = 17L;
   private static boolean wasMouseDown;
   private static final Deque<Optional<Screen>> screenQueue = new ConcurrentLinkedDeque<>();

   static {
      EventManager.INSTANCE.register(new GuiUtils());
   }

   @Deprecated
   public static void displayScreen(Object screen) {
      displayScreen((Screen)screen);
   }

   public static void displayScreen(Screen screen) {
      displayScreen(screen, screen instanceof OneConfigGui ? 2 : 1);
   }

   public static void displayScreen(Screen screen, int ticks) {
      Optional<Screen> pendingScreen = Optional.ofNullable(screen);
      screenQueue.add(pendingScreen);
      new TickDelay(() -> {
         UScreen.displayScreen(pendingScreen.orElse(null));
         screenQueue.remove(pendingScreen);
      }, ticks);
   }

   public static Deque<Optional<Screen>> getScreenQueue() {
      return screenQueue;
   }

   public static void closeScreen() {
      UScreen.displayScreen(null);
   }

   public static float getDeltaTime() {
      return deltaTime;
   }

   public static boolean wasMouseDown() {
      return wasMouseDown;
   }

   @EventHandler
   private void onRenderEvent(RenderEvent event) {
      if (event.phase == Stage.PRE) {
         if (time == -1L) {
            time = Util.getMillis();
         } else {
            long currentTime = Util.getMillis();
            deltaTime = currentTime - time;
            time = currentTime;
         }
      } else if (event.phase == Stage.POST) {
         wasMouseDown = Platform.getMousePlatform().isButtonDown(0);
      }
   }
}
