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

import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.DummyAnimation;
import cc.polyfrost.oneconfig.gui.animations.EaseInOutQuad;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.internal.utils.Notification;
import cc.polyfrost.oneconfig.renderer.asset.Icon;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import dev.southside.orbit.EventHandler;
import dev.southside.event.Stage;
import cc.polyfrost.oneconfig.events.event.RenderEvent;
import dev.southside.event.events.TickEvent;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.libs.universal.UMinecraft;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import org.jetbrains.annotations.Nullable;

public final class Notifications {
   public static final Notifications INSTANCE = new Notifications();
   private static final float DEFAULT_DURATION = 4000.0F;
   private final LinkedHashMap<Notification, Animation> notifications = new LinkedHashMap<>();
   private float frameDelta;
   private Animation welcomeAnimation;

   private Notifications() {
   }

   public void send(String title, String message, @Nullable Icon icon, float duration,
                    @Nullable Callable<Float> progress, @Nullable Runnable action) {
      Notification notification = new Notification(title, message, icon, duration, progress, action);
      this.notifications.put(notification, new DummyAnimation(-1.0F));
   }

   public void send(String title, String message, float duration, @Nullable Callable<Float> progress, @Nullable Runnable action) {
      this.send(title, message, null, duration, progress, action);
   }

   public void send(String title, String message, @Nullable Icon icon, float duration, @Nullable Callable<Float> progress) {
      this.send(title, message, icon, duration, progress, null);
   }

   public void send(String title, String message, @Nullable Icon icon, float duration, @Nullable Runnable action) {
      this.send(title, message, icon, duration, null, action);
   }

   public void send(String title, String message, float duration, @Nullable Callable<Float> progress) {
      this.send(title, message, null, duration, progress, null);
   }

   public void send(String title, String message, float duration, @Nullable Runnable action) {
      this.send(title, message, null, duration, null, action);
   }

   public void send(String title, String message, @Nullable Icon icon, @Nullable Callable<Float> progress) {
      this.send(title, message, icon, DEFAULT_DURATION, progress, null);
   }

   public void send(String title, String message, @Nullable Icon icon, @Nullable Runnable action) {
      this.send(title, message, icon, DEFAULT_DURATION, null, action);
   }

   public void send(String title, String message, @Nullable Callable<Float> progress) {
      this.send(title, message, null, DEFAULT_DURATION, progress, null);
   }

   public void send(String title, String message, @Nullable Icon icon, float duration) {
      this.send(title, message, icon, duration, null, null);
   }

   public void send(String title, String message, @Nullable Runnable action) {
      this.send(title, message, null, DEFAULT_DURATION, null, action);
   }

   public void send(String title, String message, float duration) {
      this.send(title, message, null, duration, null, null);
   }

   public void send(String title, String message, @Nullable Icon icon) {
      this.send(title, message, icon, DEFAULT_DURATION, null, null);
   }

   public void send(String title, String message) {
      this.send(title, message, null, DEFAULT_DURATION, null, null);
   }

   @EventHandler
   public void onClientRender(RenderEvent event) {
      if (event.phase == Stage.PRE) {
         this.frameDelta += GuiUtils.getDeltaTime();
      } else if (this.notifications.isEmpty()) {
         this.frameDelta = 0.0F;
      } else {
         NanoVGHelper.INSTANCE.setupAndDraw(this::renderNotifications);
         this.frameDelta = 0.0F;
      }
   }

   private void renderNotifications(long nvgContext) {
      float desiredPosition = -16.0F;
      float scale = OneConfigGui.getNotificationScaleFactor();
      for (Map.Entry<Notification, Animation> entry : this.notifications.entrySet()) {
         Animation animation = entry.getValue();
         if (animation.getEnd() == -1.0F) {
            entry.setValue(new DummyAnimation(desiredPosition));
         } else if (desiredPosition != animation.getEnd()) {
            entry.setValue(new EaseInOutQuad(250, animation.get(0.0F), desiredPosition, false));
         }
         float height = entry.getKey().draw(nvgContext,
            (float)UResolution.getWindowHeight() / scale + entry.getValue().get(this.frameDelta), scale, this.frameDelta);
         desiredPosition -= height + 16.0F;
      }
      this.notifications.entrySet().removeIf(entry -> entry.getKey().isFinished());
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if ((Boolean)Preferences.firstLaunch.getValue()
         && event.getState() == Stage.PRE
         && !(Platform.getGuiPlatform().getCurrentScreen() instanceof OneConfigGui)
         && Platform.getServerPlatform().doesPlayerExist()
         && UMinecraft.getMinecraft().player.tickCount > 20) {
         Preferences.firstLaunch.setValue(false);
         Preferences.getInstance().save();
         this.welcomeAnimation = new EaseInOutQuad(4000, 0.0F, 1.0F, false);
         String message = "Press '" + Preferences.INSTANCE.oneConfigKeyBind.getValue().getDisplay() + "' to open the Click GUI.";
         this.send("Welcome to Southside!", message, new Icon(SVGs.SOUTHSIDE), -1.0F,
            this::getWelcomeProgress, () -> GuiUtils.displayScreen(OneConfigGui.create()));
      }
   }

   private Float getWelcomeProgress() {
      if (!(Platform.getGuiPlatform().getCurrentScreen() instanceof OneConfigGui) && !Preferences.oneconfigOpened) {
         return 0.0F;
      }
      Preferences.oneconfigOpened = true;
      Preferences.getInstance().save();
      return this.welcomeAnimation.get(GuiUtils.getDeltaTime());
   }
}
