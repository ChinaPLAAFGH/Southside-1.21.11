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

import com.google.gson.annotations.SerializedName;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import org.jetbrains.annotations.Nullable;

public class Position {
   public AnchorPosition anchor;
   public float x;
   public float y;
   private float width;
   private float height;
   @Nullable
   private Hud hud;

   public Position(Hud hud, float x, float y, float width, float height) {
      this(hud, x, y, width, height, 1920.0F, 1080.0F);
   }

   public Position(Hud hud, float x, float y, float width, float height, float screenWidth, float screenHeight) {
      this.hud = hud;
      setSize(width, height);
      setPosition(x, y, screenWidth, screenHeight);
   }

   public void setPosition(float x, float y, float screenWidth, float screenHeight) {
      float rightX = x + width;
      float bottomY = y + height;
      if (x <= screenWidth / 3.0F && y <= screenHeight / 3.0F) {
         anchor = AnchorPosition.TOP_LEFT;
      } else if (rightX >= screenWidth / 3.0F * 2.0F && y <= screenHeight / 3.0F) {
         anchor = AnchorPosition.TOP_RIGHT;
      } else if (x <= screenWidth / 3.0F && bottomY >= screenHeight / 3.0F * 2.0F) {
         anchor = AnchorPosition.BOTTOM_LEFT;
      } else if (rightX >= screenWidth / 3.0F * 2.0F && bottomY >= screenHeight / 3.0F * 2.0F) {
         anchor = AnchorPosition.BOTTOM_RIGHT;
      } else if (y <= screenHeight / 3.0F) {
         anchor = AnchorPosition.TOP_CENTER;
      } else if (x <= screenWidth / 3.0F) {
         anchor = AnchorPosition.MIDDLE_LEFT;
      } else if (rightX >= screenWidth / 3.0F * 2.0F) {
         anchor = AnchorPosition.MIDDLE_RIGHT;
      } else if (bottomY >= screenHeight / 3.0F * 2.0F) {
         anchor = AnchorPosition.BOTTOM_CENTER;
      } else {
         anchor = AnchorPosition.MIDDLE_CENTER;
      }

      this.x = x - getAnchorX(screenWidth) + getAnchorX(width);
      this.y = y - getAnchorY(screenHeight) + getAnchorY(height);
   }

   public void setPosition(float x, float y) {
      setPosition(x, y, UResolution.getScaledWidth(), UResolution.getScaledHeight());
   }

   public void setSize(float width, float height) {
      this.width = width;
      this.height = height;
   }

   public void updateSizePosition(float width, float height) {
      float x = getX();
      float y = getY();
      setSize(width, height);
      setPosition(x, y);
   }

   public float getX(float screenWidth) {
      return x + getAnchorX(screenWidth) - getAnchorX(width);
   }

   public float getX() {
      return getX(UResolution.getScaledWidth());
   }

   public void setX(float x) {
      this.x = x - getAnchorX(UResolution.getScaledWidth()) + getAnchorX(width);
   }

   public float getY(float screenHeight) {
      return y + getAnchorY(screenHeight) - getAnchorY(height);
   }

   public float getY() {
      return getY(UResolution.getScaledHeight());
   }

   public void setY(float y) {
      this.y = y - getAnchorY(UResolution.getScaledHeight()) + getAnchorY(height);
   }

   public float getRightX(float screenWidth) {
      return getX(screenWidth) + width;
   }

   public float getRightX() {
      return getRightX(UResolution.getScaledWidth());
   }

   public float getBottomY(float screenHeight) {
      return getY(screenHeight) + height;
   }

   public float getBottomY() {
      return getBottomY(UResolution.getScaledHeight());
   }

   public float getCenterX(float screenWidth) {
      return getX(screenWidth) + width / 2.0F;
   }

   public float getCenterX() {
      return getCenterX(UResolution.getScaledWidth());
   }

   public float getCenterY(float screenHeight) {
      return getY(screenHeight) + height / 2.0F;
   }

   public float getCenterY() {
      return getCenterY(UResolution.getScaledHeight());
   }

   public float getWidth() {
      return width;
   }

   public float getHeight() {
      return height;
   }

   private float getAnchorX(float value) {
      return value * anchor.x;
   }

   private float getAnchorY(float value) {
      return value * anchor.y;
   }

   public static AnchorPosition getAnchor(int ordinal) {
      return switch (ordinal) {
         case 1 -> AnchorPosition.TOP_CENTER;
         case 2 -> AnchorPosition.TOP_RIGHT;
         case 3 -> AnchorPosition.MIDDLE_LEFT;
         case 4 -> AnchorPosition.MIDDLE_CENTER;
         case 5 -> AnchorPosition.MIDDLE_RIGHT;
         case 6 -> AnchorPosition.BOTTOM_LEFT;
         case 7 -> AnchorPosition.BOTTOM_CENTER;
         case 8 -> AnchorPosition.BOTTOM_RIGHT;
         default -> AnchorPosition.TOP_LEFT;
      };
   }

   public AnchorPosition getAnchor() {
      return anchor;
   }

   public Hud getHud() {
      return hud;
   }

   public void setHud(Hud hud) {
      this.hud = hud;
   }

   public enum AnchorPosition {
      @SerializedName("0")
      TOP_LEFT(0.0F, 0.0F),
      @SerializedName("1")
      TOP_CENTER(0.5F, 0.0F),
      @SerializedName("2")
      TOP_RIGHT(1.0F, 0.0F),
      @SerializedName("3")
      MIDDLE_LEFT(0.0F, 0.5F),
      @SerializedName("4")
      MIDDLE_CENTER(0.5F, 0.5F),
      @SerializedName("5")
      MIDDLE_RIGHT(1.0F, 0.5F),
      @SerializedName("6")
      BOTTOM_LEFT(0.0F, 1.0F),
      @SerializedName("7")
      BOTTOM_CENTER(0.5F, 1.0F),
      @SerializedName("8")
      BOTTOM_RIGHT(1.0F, 1.0F);

      public final float x;
      public final float y;

      AnchorPosition(float x, float y) {
         this.x = x;
         this.y = y;
      }
   }
}
