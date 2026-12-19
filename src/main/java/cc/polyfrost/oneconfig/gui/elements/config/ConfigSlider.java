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

import dev.southside.utils.render.Glass;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import com.google.gson.internal.LazilyParsedNumber;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.gui.elements.IFocusable;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.EaseInOutCubic;
import cc.polyfrost.oneconfig.gui.animations.EaseInOutQuart;
import cc.polyfrost.oneconfig.gui.animations.EaseOutExpo;
import cc.polyfrost.oneconfig.gui.animations.DummyAnimation;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.gui.elements.text.NumberInputField;
import cc.polyfrost.oneconfig.platform.Platform;
import cc.polyfrost.oneconfig.utils.MathUtils;
import java.lang.reflect.Field;

public class ConfigSlider extends BasicOption implements IFocusable {
   private static final int STEP_POPUP_DURATION = 400;
   private static final int INDICATOR_POPUP_DURATION = 200;
   private static final float STEP_HEIGHT_TOTAL = 16.0F;
   private static final float STEP_HEIGHT_HOVER = 10.0F;
   private static final float TOUCH_TARGET_TOTAL = 16.0F;
   private static final float TOUCH_TARGET_HOVER = 16.0F;
   private static final float TOUCH_TARGET_DRAG = 10.0F;
   private static final int TRACK_OFFSET = 352;
   private static final int TRACK_WIDTH = 512;

   private final NumberInputField inputField;
   private final float min;
   private final float max;
   private final int step;
   private final boolean instant;
   private final float increment;
   private boolean dragging;
   private boolean mouseWasDown;
   private Animation stepsAnimation;
   private Animation targetAnimation;
   private Animation stepSlideAnimation;
   private float animationStart;
   private float lastSliderTarget = 1.0F;
   private boolean animReset;
   private float lastX = -1.0F;

   public ConfigSlider(
      Field field, Object parent, String name, String description, String category, String subcategory,
      float min, float max, int step, boolean instant, float increment
   ) {
      super(field, parent, name, description, category, subcategory, 2);
      this.min = min;
      this.max = max;
      this.step = step;
      this.instant = instant;
      this.increment = increment;
      this.inputField = new NumberInputField(84, 32, 0.0F, min, max, step != 0 ? (float)step : 1.0F);
      this.stepsAnimation = new DummyAnimation(0.0F);
      this.targetAnimation = new DummyAnimation(0.0F);
      this.stepSlideAnimation = new DummyAnimation(1.0F);
   }

   public ConfigSlider(
      Field field, Object parent, String name, String description, String category, String subcategory,
      float min, float max, int step
   ) {
      this(field, parent, name, description, category, subcategory, min, max, step, false, 0.1F);
   }

   @Override
   public int getHeight() {
      return 32;
   }

   @Override
   public void onMouseClicked(double mouseX, double mouseY, int button) {
      if (this.isEnabled()) {
         this.inputField.onClick(button);
      }
   }

   @Override
   public void onMouseReleased(double mouseX, double mouseY, int button) {
      if (this.isEnabled()) {
         this.inputField.onMouseReleased(button);
      }
   }

   @Override
   public void onCharTyped(int character) {
      this.inputField.charTyped(character);
   }

   @Override
   public void onKeyPressed(int keyCode) {
      this.inputField.keyPressed(keyCode);
   }

   @Override
   public boolean hasFocus() {
      return this.inputField.isToggled();
   }

   private void setValue(float value) {
      try {
         this.set(value);
      } catch (IllegalAccessException ignored) {
      }
   }

   private int getStepCoordinate(int mouseX, int baseX) {
      Integer nearest = null;
      for (float candidateX = (float)(baseX + TRACK_OFFSET);
           candidateX <= (float)(baseX + TRACK_OFFSET + TRACK_WIDTH);
           candidateX += (float)TRACK_WIDTH / ((this.max - this.min) / (float)this.step)) {
         if (nearest == null || Math.abs((float)mouseX - candidateX) < (float)Math.abs(mouseX - nearest)) {
            nearest = (int)candidateX;
         }
      }
      return nearest == null ? 0 : nearest;
   }

   private int valueToX(float value, int trackStart, int trackEnd) {
      float mapped = MathUtils.map(value, this.min, this.max, (float)trackStart, (float)trackEnd);
      return (int)MathUtils.clamp(mapped, (float)trackStart, (float)trackEnd);
   }

   private float xToValue(int handleX, int trackStart, int trackEnd) {
      return (float)MathUtils.mapIncrement(
         (double)handleX, (double)trackStart, (double)trackEnd, (double)this.min, (double)this.max, (double)this.increment
      );
   }

   @Override
   public void draw(long context, int x, int y, InputHandler input) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      int trackStart = x + TRACK_OFFSET;
      int trackEnd = trackStart + TRACK_WIDTH;
      int handleX = 0;
      float value = 0.0F;
      boolean hovered = input.isAreaHovered((float)trackStart, (float)y, (float)TRACK_WIDTH, 32.0F) && this.isEnabled();
      this.inputField.disable(!this.isEnabled());
      if (!this.isEnabled()) {
         renderer.setAlpha(context, 0.5F);
      }

      boolean mouseDown = Platform.getMousePlatform().isButtonDown(0);
      if (hovered && mouseDown && !this.mouseWasDown) {
         this.dragging = true;
      }
      boolean mousePressed = !this.mouseWasDown && mouseDown;
      this.mouseWasDown = mouseDown;
      if (this.dragging) {
         handleX = (int)MathUtils.clamp(input.mouseX(), (float)trackStart, (float)trackEnd);
         if (this.step > 0) {
            handleX = this.getStepCoordinate(handleX, x);
         }
         value = this.xToValue(handleX, trackStart, trackEnd);
      } else if (this.inputField.isToggled() || this.inputField.arrowsClicked()) {
         value = this.inputField.getCurrentValue();
         handleX = this.valueToX(value, trackStart, trackEnd);
      }

      if ((this.dragging && input.isClicked()) || this.inputField.isToggled() || this.inputField.arrowsClicked()) {
         this.dragging = false;
         if (this.step > 0) {
            handleX = this.getStepCoordinate(handleX, x);
            value = this.xToValue(handleX, trackStart, trackEnd);
         }
         this.setValue(value);
      } else if (this.dragging && this.instant) {
         this.setValue(value);
      }

      float trackProgress = this.stepsAnimation.get();
      float fillProgress = this.targetAnimation.get();
      if (this.isEnabled()) {
         if (this.dragging && mousePressed) {
            this.stepsAnimation = new EaseOutExpo(STEP_POPUP_DURATION, trackProgress, 1.0F, false);
            this.targetAnimation = new EaseOutExpo(INDICATOR_POPUP_DURATION, fillProgress, TOUCH_TARGET_DRAG / TOUCH_TARGET_TOTAL, false);
            this.animReset = true;
         } else if (!this.dragging && hovered) {
            if (this.targetAnimation.getEnd() != 1.0F) {
               this.stepsAnimation = new EaseOutExpo(STEP_POPUP_DURATION, trackProgress, STEP_HEIGHT_HOVER / STEP_HEIGHT_TOTAL, false);
               this.targetAnimation = new EaseInOutQuart(INDICATOR_POPUP_DURATION, fillProgress, 1.0F, false);
               this.animReset = true;
            }
         } else if (!this.dragging && this.animReset) {
            this.stepsAnimation = new EaseOutExpo(STEP_POPUP_DURATION, trackProgress, 0.0F, false);
            this.targetAnimation = new EaseOutExpo(INDICATOR_POPUP_DURATION, fillProgress, 0.0F, false);
            this.animReset = false;
         }
      }

      if (!this.dragging && !this.inputField.isToggled()) {
         try {
            Object fieldValue = this.get();
            try {
               if (fieldValue instanceof LazilyParsedNumber parsed) {
                  value = parsed.floatValue();
               } else if (fieldValue instanceof Double doubleValue) {
                  value = doubleValue.floatValue();
               } else if (fieldValue instanceof Integer integerValue) {
                  value = integerValue.floatValue();
               } else {
                  value = (Float)fieldValue;
               }
            } catch (ClassCastException ignored) {
               System.err.println("?");
            }
            handleX = this.valueToX(value, trackStart, trackEnd);
         } catch (IllegalAccessException ignored) {
         }
      }
      if (!this.inputField.isToggled()) {
         this.inputField.setCurrentValue(value);
      }

      if (this.stepSlideAnimation.isFinished()
         && this.lastSliderTarget != -1.0F
         && this.lastSliderTarget != (float)handleX
         && (!this.dragging || mousePressed || this.step > 0)
         && this.lastX == (float)x) {
         this.animationStart = this.lastSliderTarget;
         this.stepSlideAnimation = new EaseInOutCubic(
            Preferences.INSTANCE.trackerResponseDuration.getValue().intValue(), 0.0F, 1.0F, false
         );
      }
      float slideProgress = this.stepSlideAnimation.get();
      this.lastSliderTarget = (float)handleX;
      this.lastX = (float)x;
      handleX = (int)((float)handleX * slideProgress + this.animationStart * (1.0F - slideProgress));
      float trackRadius = 4.0F;
      if (this.step > 0) {
         trackRadius *= 1.0F - Math.min(trackProgress, STEP_HEIGHT_HOVER / STEP_HEIGHT_TOTAL) * STEP_HEIGHT_TOTAL / STEP_HEIGHT_HOVER;
      }

      renderer.drawText(context, this.name, (float)x, (float)(y + 17), this.nameColor, 14.0F, Fonts.defaultFont);
      Glass.control(context, (float)trackStart, (float)(y + 13), (float)TRACK_WIDTH, 4.0F, trackRadius, Glass.Style.SUBTLE, 1.0F);
      renderer.drawRoundedRect(context, (float)trackStart, (float)(y + 13 - 1), (float)(handleX - x - TRACK_OFFSET), 6.0F, Colors.PRIMARY_500, 4.0F);
      if (this.step > 0 && trackProgress > 0.05F) {
         float tickHeight = trackProgress * STEP_HEIGHT_TOTAL;
         for (float tickX = (float)(x + TRACK_OFFSET + 2); tickX <= (float)trackEnd;
              tickX += (float)TRACK_WIDTH / ((this.max - this.min) / (float)this.step)) {
            int color = (float)handleX > tickX - 2.0F ? Colors.PRIMARY_500 : Colors.GRAY_300;
            renderer.drawRoundedRect(context, tickX - 2.0F, (float)(y + 16 - 1) - tickHeight / 2.0F, 4.0F, tickHeight, color, 2.0F);
         }
      }
      Glass.control(context, (float)(handleX - 12), (float)(y + 4), 24.0F, 24.0F, 12.0F, Glass.Style.LIGHT, 1.0F);
      if (fillProgress > 0.02F) {
         renderer.drawRoundedRect(
            context, (float)handleX - TOUCH_TARGET_HOVER / 2.0F * fillProgress, (float)(y + 16) - TOUCH_TARGET_HOVER / 2.0F * fillProgress,
            TOUCH_TARGET_HOVER * fillProgress, TOUCH_TARGET_HOVER * fillProgress, Colors.PRIMARY_500, 12.0F
         );
      }
      this.inputField.draw(context, (float)(x + 892), (float)y, input);
      renderer.setAlpha(context, 1.0F);
   }
}
