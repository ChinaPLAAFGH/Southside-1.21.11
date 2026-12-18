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

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.options.WrappedValue;
import cc.polyfrost.oneconfig.config.options.impl.Button;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.platform.Platform;
import dev.southside.utils.MinecraftInstance;
import net.minecraft.client.gui.GuiGraphics;

public abstract class Hud implements MinecraftInstance {
   public Button resetPosition = new Button("Reset Position", "Reset", "Reset HUD to default position", 1, this::resetPosition);
   public Switch locked = new Switch("Locked", "If the position is locked", 2, false);
   public WrappedValue<Position> position = new WrappedValue<>("HUD Position", new Position(null, 0.0F, 0.0F, 0.0F, 0.0F));
   public Slider scale = new Slider("Scale", 0.2F, 10.0F, "The scale of the HUD", false, 1);
   private transient Config config;
   public float deltaTicks;
   private float defaultScale;
   private Position defaultPosition;
   public Switch showInChat = new Switch("Show in Chat", true);
   public Switch showInDebug = new Switch("Show in F3 (Debug)", false);
   public Switch showInGuis = new Switch("Show in GUIs", true);

   public Hud(float x, float y, int positionAlignment, float scale) {
      this.scale.setValue(scale);
      this.position.setValue(new Position(this, 0.0F, 0.0F, getWidth(scale, true), getHeight(scale, true)));
      this.position.getValue().anchor = Position.getAnchor(positionAlignment);
      defaultPosition = new Position(this, 0.0F, 0.0F, getWidth(scale, true), getHeight(scale, true));
      defaultPosition.setX(x);
      defaultPosition.setY(y);
      defaultPosition.anchor = Position.getAnchor(positionAlignment);
      defaultScale = scale;
   }

   public Hud(float x, float y, float scale) {
      this(x, y, 0, scale);
   }

   public Hud(float x, float y) {
      this(x, y, 1.0F);
   }

   public Hud() {
      this(0.0F, 0.0F, 1.0F);
   }

   public abstract void draw(GuiGraphics context, UMatrixStack matrices, float x, float y, float scale, boolean example);

   public abstract float getWidth(float scale, boolean example);

   public abstract float getHeight(float scale, boolean example);

   public void preRender(boolean example) {
   }

   public void resetPosition() {
      Position defaults = defaultPosition;
      float width = position.getValue().getWidth();
      float height = position.getValue().getHeight();
      scale.setValue(defaultScale);
      position.getValue().anchor = defaults.anchor;
      float xFactor = position.getValue().anchor.x;
      float yFactor = position.getValue().anchor.y;
      if (xFactor == 0.0F) {
         position.getValue().setX(defaults.getX());
      } else if (xFactor == 0.5F) {
         position.getValue().setX(defaults.getCenterX() - width / 2.0F);
      } else {
         position.getValue().setX(defaults.getRightX() - width);
      }

      if (yFactor == 0.0F) {
         position.getValue().setY(defaults.getY());
      } else if (yFactor == 0.5F) {
         position.getValue().setY(defaults.getCenterY() - height / 2.0F);
      } else {
         position.getValue().setY(defaults.getBottomY() - height);
      }
   }

   public void drawAll(GuiGraphics context, UMatrixStack matrices, boolean example) {
      if (example || shouldShow()) {
         preRender(example);
         float factor = getScale();
         Position current = position.getValue();
         current.setSize(getWidth(factor, example), getHeight(factor, example));
         draw(context, matrices, current.getX(), current.getY(), factor, example);
      }
   }

   public boolean shouldShow() {
      if (!showInGuis.getValue()
         && Platform.getGuiPlatform().getCurrentScreen() != null
         && !(Platform.getGuiPlatform().getCurrentScreen() instanceof OneConfigGui)) {
         return false;
      } else if (!showInChat.getValue() && Platform.getGuiPlatform().isInChat()) {
         return false;
      } else {
         return showInDebug.getValue() || !Platform.getGuiPlatform().isInDebug();
      }
   }

   public boolean isEnabled() {
      return config == null || config.isEnabled();
   }

   public boolean isLocked() {
      return locked.getValue() && (config == null || config.isEnabled());
   }

   public void setConfig(Config config) {
      this.config = config;
   }

   public Config getConfig() {
      return config;
   }

   public float getScale() {
      return scale.getValue().floatValue();
   }

   public void setScale(float scale, boolean example) {
      this.scale.setValue(scale);
      position.getValue().updateSizePosition(getWidth(scale, example), getHeight(scale, example));
   }
}
