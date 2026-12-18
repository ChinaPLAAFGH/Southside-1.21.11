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

package cc.polyfrost.oneconfig.internal;

import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.internal.config.OneConfigConfig;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.config.core.ConfigCore;
import cc.polyfrost.oneconfig.internal.config.core.KeyBindHandler;
import cc.polyfrost.oneconfig.internal.hud.HudCore;
import cc.polyfrost.oneconfig.utils.Notifications;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import cc.polyfrost.oneconfig.events.EventManager;
import cc.polyfrost.oneconfig.events.event.ShutdownEvent;
import cc.polyfrost.oneconfig.internal.config.compatibility.forge.ForgeCompat;
import dev.southside.orbit.EventHandler;
import cc.polyfrost.oneconfig.internal.gui.BlurHandler;
import dev.southside.Southside;
import dev.southside.event.Stage;
import dev.southside.event.events.TickEvent;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class OneConfig {
   public static final OneConfig INSTANCE = new OneConfig();
   public static final Logger LOGGER = LogManager.getLogger("OneConfig");
   public static boolean initialized = false;

   private static final long SAVE_INTERVAL = TimeUnit.SECONDS.toNanos(30);
   private long lastSave;

   public OneConfig() {
      EventManager.INSTANCE.register(this);
   }

   public void init() {
      if (initialized) {
         return;
      }

      OneConfigConfig.getInstance();
      Preferences.getInstance();
      for (Mod descriptor : ForgeCompat.compatMods.keySet()) {
         ConfigCore.mods.add(descriptor);
      }

      Notifications notificationListener = Objects.requireNonNull(Notifications.INSTANCE);
      EventManager.INSTANCE.register(notificationListener);
      GuiUtils.getDeltaTime();

      try {
         EventManager.INSTANCE.register(BlurHandler.INSTANCE);
      } catch (Exception exception) {
         exception.printStackTrace();
      }

      finish();
      lastSave = System.nanoTime();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!initialized || event.getState() != Stage.POST || Southside.INSTANCE.shutdownStarted.get()) return;
      long now = System.nanoTime();
      if (now - lastSave >= SAVE_INTERVAL) {
         lastSave = now;
         ConfigCore.saveAll();
      }
   }

   @EventHandler
   public void onShutdown(ShutdownEvent event) {
      if (initialized) ConfigCore.saveAll();
   }

   private static void finish() {
      EventManager.INSTANCE.register(new HudCore());
      EventManager.INSTANCE.register(KeyBindHandler.INSTANCE);
      ConfigCore.sortMods();
      initialized = true;
   }
}
