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

package cc.polyfrost.oneconfig.internal.gui;

import cc.polyfrost.oneconfig.config.options.impl.HUD;
import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.hud.Position;
import cc.polyfrost.oneconfig.internal.hud.HudCore;
import cc.polyfrost.oneconfig.internal.hud.utils.GrabOffset;
import cc.polyfrost.oneconfig.internal.hud.utils.SnappingLine;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.AssetHelper;
import cc.polyfrost.oneconfig.renderer.asset.NVGAsset;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.internal.config.core.ConfigCore;
import cc.polyfrost.oneconfig.libs.universal.UScreen;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import cc.polyfrost.oneconfig.gui.GuiPause;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.utils.MathUtils;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

public class HudGui extends UScreen implements GuiPause {
   private static final int SNAPPING_DISTANCE = 10;
   private final HashMap<Hud, GrabOffset> editingHuds = new HashMap<>();
   private boolean isDragging;
   private boolean isSelecting;
   private float selectX;
   private float selectY;
   public boolean isScaling;
   private String superSecretString = "";

   @Override
   public void initScreen(int width, int height) {
      HudCore.editing = true;
      super.initScreen(width, height);
   }

   @Override
   public void onDrawScreen(@NotNull UMatrixStack matrices, GuiGraphics context, int mouseX, int mouseY, float partialTicks) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      int lineWidth = Math.max(1, Math.round(Math.min(UResolution.getWindowWidth() / 1920.0F, UResolution.getWindowHeight() / 1080.0F)));
      if (isDragging) {
         renderer.setupAndDraw(vg -> setHudPositions(vg, mouseX, mouseY, true, true, lineWidth));
      } else if (isSelecting) {
         getHudsInRegion(selectX, selectY, mouseX, mouseY);
      } else if (isScaling && editingHuds.size() == 1) {
         renderer.setupAndDraw(vg -> {
            Hud hud = editingHuds.keySet().iterator().next();
            Position position = hud.position.getValue();
            float snappedX = getXSnapping(vg, lineWidth, mouseX, position.getWidth(), false);
            float scale = (snappedX - position.getX()) / (position.getWidth() / hud.getScale());
            hud.setScale(MathUtils.clamp(scale, 0.2F, 10.0F), true);
         });
      }

      float scaleFactor = UResolution.getScaleFactor();
      boolean hasHud = false;
      for (Hud hud : HudCore.huds.values()) {
         if (!hud.isEnabled()) continue;
         hud.drawAll(context, matrices, true);
         hasHud = true;
      }
      if (!hasHud && !isSelecting) return;
      // Paint editor annotations above the previews, together in framebuffer coordinates.
      renderer.setupAndDraw(vg -> {
         for (Hud hud : HudCore.huds.values()) {
            if (!hud.isEnabled()) continue;
            Position position = hud.position.getValue();
            float x = position.getX() * scaleFactor, y = position.getY() * scaleFactor;
            float w = position.getWidth() * scaleFactor, h = position.getHeight() * scaleFactor;
            boolean selected = editingHuds.containsKey(hud);
            if (selected) {
               renderer.drawText(vg, position.anchor.toString(), x + 2.0F * scaleFactor, y - 6.0F * scaleFactor,
                  0xFF000000, 10.0F * scaleFactor, Fonts.MINECRAFT_REGULAR);
               renderer.drawRect(vg, x, y, w, h, 0x3C008080);
            }
            if (hud.isLocked()) renderer.drawRect(vg, x, y, w, h, 0x3CEE2424);
            drawSelectionBorder(renderer, position, scaleFactor, lineWidth, vg);
            if (selected && editingHuds.size() == 1) {
               renderer.drawRect(vg, x + w - 4.0F * scaleFactor, y + h - 4.0F * scaleFactor,
                  8.0F * scaleFactor, 8.0F * scaleFactor, 0xC8008080);
            }
         }
         if (isSelecting) renderer.drawRect(vg, selectX * scaleFactor, selectY * scaleFactor,
            (mouseX - selectX) * scaleFactor, (mouseY - selectY) * scaleFactor, 0x640000FF);
      });
   }

   private static void drawSelectionBorder(NanoVGHelper renderer, Position position, float scale, int lineWidth, long vg) {
      renderer.drawLine(
         vg, position.getX() * scale - lineWidth / 2.0F, position.getY() * scale - lineWidth / 2.0F,
         position.getRightX() * scale + lineWidth / 2.0F, position.getY() * scale - lineWidth / 2.0F,
         lineWidth, 0xFFFFFFFF
      );
      renderer.drawLine(
         vg, position.getX() * scale - lineWidth / 2.0F, position.getBottomY() * scale + lineWidth / 2.0F,
         position.getRightX() * scale + lineWidth / 2.0F, position.getBottomY() * scale + lineWidth / 2.0F,
         lineWidth, 0xFFFFFFFF
      );
      renderer.drawLine(
         vg, position.getX() * scale - lineWidth / 2.0F, position.getY() * scale - lineWidth / 2.0F,
         position.getX() * scale - lineWidth / 2.0F, position.getBottomY() * scale + lineWidth / 2.0F,
         lineWidth, 0xFFFFFFFF
      );
      renderer.drawLine(
         vg, position.getRightX() * scale + lineWidth / 2.0F, position.getY() * scale - lineWidth / 2.0F,
         position.getRightX() * scale + lineWidth / 2.0F, position.getBottomY() * scale + lineWidth / 2.0F,
         lineWidth, 0xFFFFFFFF
      );
   }

   @Override
   public void onMouseClicked(double mouseX, double mouseY, int mouseButton) {
      super.onMouseClicked(mouseX, mouseY, mouseButton);
      if (mouseButton == 1) {
         for (Hud hud : editingHuds.keySet()) {
            if (mouseClickedHud(hud, (float)mouseX, (float)mouseY) && !hud.isLocked()) {
               float x = hud.position.getValue().getX();
               float y = hud.position.getValue().getY();
               hud.position.getValue().anchor = Position.getAnchor((hud.position.getValue().anchor.ordinal() + 1) % 9);
               hud.position.getValue().setX(x);
               hud.position.getValue().setY(y);
               return;
            }
         }
      }
      if (mouseButton != 0) {
         return;
      }

      isDragging = false;
      isSelecting = false;
      isScaling = false;
      if (editingHuds.size() == 1) {
         Position position = (editingHuds.keySet().iterator().next()).position.getValue();
         if (mouseX >= (position.getRightX() - 7.0F) && mouseX <= (position.getRightX() + 7.0F)
            && mouseY >= (position.getBottomY() - 7.0F) && mouseY <= (position.getBottomY() + 7.0F)) {
            isScaling = true;
            return;
         }
      }

      for (Hud hud : HudCore.huds.values()) {
         if (hud.isEnabled() && mouseClickedHud(hud, (float)mouseX, (float)mouseY) && !hud.isLocked()) {
            if (!editingHuds.containsKey(hud)) {
               if (!UKeyboard.isCtrlKeyDown()) {
                  editingHuds.clear();
               }
               editingHuds.put(hud, new GrabOffset());
            }
            isDragging = true;
            editingHuds.forEach((selectedHud, offset) -> offset.setOffset(
               (float)(mouseX - selectedHud.position.getValue().getX()),
               (float)(mouseY - selectedHud.position.getValue().getY())
            ));
            return;
         }
      }

      isSelecting = true;
      selectX = (float)mouseX;
      selectY = (float)mouseY;
   }

   @Override
   public void onMouseReleased(double mouseX, double mouseY, int mouseButton) {
      isDragging = false;
      isSelecting = false;
      isScaling = false;
      super.onMouseReleased(mouseX, mouseY, mouseButton);
   }

   @Override
   public void onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (!isDragging) {
         editingHuds.forEach((hud, offset) -> offset.setOffset(-hud.position.getValue().getX(), -hud.position.getValue().getY()));
         if (keyCode == GLFW.GLFW_KEY_UP) {
            setHudPositions(0.0F, -1.0F, false);
         } else if (keyCode == GLFW.GLFW_KEY_DOWN) {
            setHudPositions(0.0F, 1.0F, false);
         } else if (keyCode == GLFW.GLFW_KEY_LEFT) {
            setHudPositions(-1.0F, 0.0F, false);
         } else if (keyCode == GLFW.GLFW_KEY_RIGHT) {
            setHudPositions(1.0F, 0.0F, false);
         }
         super.onKeyPressed(keyCode, scanCode, modifiers);
      }
   }

   @Override
   public void onCharTyped(int codePoint, int modifiers) {
      if (!isDragging) {
         superSecretMethod((char)codePoint);
         super.onCharTyped(codePoint, modifiers);
      }
   }

   @Override
   public void onScreenClose() {
      super.onScreenClose();
      HudCore.editing = false;
      ConfigCore.saveAll();
      GuiUtils.displayScreen(OneConfigGui.create());
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private void getHudsInRegion(float x1, float y1, float x2, float y2) {
      if (x1 > x2) {
         float oldX = x1;
         x1 = x2;
         x2 = oldX;
      }
      if (y1 > y2) {
         float oldY = y1;
         y1 = y2;
         y2 = oldY;
      }

      editingHuds.clear();
      for (Hud hud : HudCore.huds.values()) {
         if (hud.isEnabled() && !hud.isLocked()) {
            Position position = hud.position.getValue();
            if ((x1 <= position.getX() && x2 >= position.getX() || x1 <= position.getRightX() && x2 >= position.getRightX())
               && (y1 <= position.getY() && y2 >= position.getY() || y1 <= position.getBottomY() && y2 >= position.getBottomY())) {
               editingHuds.put(hud, new GrabOffset());
            }
         }
      }
   }

   private void setHudPositions(long vg, float mouseX, float mouseY, boolean snap, boolean locked, int lineWidth) {
      for (Hud hud : editingHuds.keySet()) {
         GrabOffset offset = editingHuds.get(hud);
         Position position = hud.position.getValue();
         float x = mouseX - offset.getX();
         float y = mouseY - offset.getY();
         if (editingHuds.size() == 1 && snap) {
            x = getXSnapping(vg, lineWidth, x, position.getWidth(), true);
            y = getYSnapping(vg, lineWidth, y, position.getHeight(), true);
         }
         if (locked) {
            if (x < 0.0F) {
               x = 0.0F;
            } else if (x + position.getWidth() > UResolution.getScaledWidth()) {
               x = UResolution.getScaledWidth() - position.getWidth();
            }
            if (y < 0.0F) {
               y = 0.0F;
            } else if (y + position.getHeight() > UResolution.getScaledHeight()) {
               y = UResolution.getScaledHeight() - position.getHeight();
            }
         }
         position.setPosition(x, y);
      }
   }

   private void setHudPositions(float mouseX, float mouseY, boolean locked) {
      setHudPositions(0L, mouseX, mouseY, false, locked, 0);
   }

   private boolean mouseClickedHud(Hud hud, float mouseX, float mouseY) {
      Position position = hud.position.getValue();
      return mouseX >= position.getX() && mouseX <= position.getRightX() && mouseY >= position.getY() && mouseY <= position.getBottomY();
   }

   private float getXSnapping(long vg, float lineWidth, float x, float width, boolean multipleSides) {
      ArrayList<Float> lines = getXSnappingLines();
      ArrayList<SnappingLine> snappingLines = new ArrayList<>();
      float closest = SNAPPING_DISTANCE / UResolution.getScaleFactor();
      for (Float line : lines) {
         SnappingLine snappingLine = new SnappingLine(line, x, width, multipleSides);
         if (Math.round(snappingLine.getDistance()) == Math.round(closest)) {
            snappingLines.add(snappingLine);
         } else if (snappingLine.getDistance() < closest) {
            closest = snappingLine.getDistance();
            snappingLines.clear();
            snappingLines.add(snappingLine);
         }
      }
      if (snappingLines.isEmpty()) {
         return x;
      }
      for (SnappingLine snappingLine : snappingLines) {
         snappingLine.drawLine(vg, lineWidth, true);
      }
      return snappingLines.get(0).getPosition();
   }

   private ArrayList<Float> getXSnappingLines() {
      ArrayList<Float> lines = new ArrayList<>();
      lines.add(UResolution.getScaledWidth() / 2.0F);
      for (Hud hud : HudCore.huds.values()) {
         if (hud.isEnabled() && !editingHuds.containsKey(hud)) {
            lines.add(hud.position.getValue().getX());
            lines.add(hud.position.getValue().getCenterX());
            lines.add(hud.position.getValue().getRightX());
         }
      }
      return lines;
   }

   private float getYSnapping(long vg, float lineWidth, float y, float height, boolean multipleSides) {
      ArrayList<Float> lines = getYSnappingLines();
      ArrayList<SnappingLine> snappingLines = new ArrayList<>();
      float closest = SNAPPING_DISTANCE / UResolution.getScaleFactor();
      for (Float line : lines) {
         SnappingLine snappingLine = new SnappingLine(line, y, height, multipleSides);
         if (Math.round(snappingLine.getDistance()) == Math.round(closest)) {
            snappingLines.add(snappingLine);
         } else if (snappingLine.getDistance() < closest) {
            closest = snappingLine.getDistance();
            snappingLines.clear();
            snappingLines.add(snappingLine);
         }
      }
      if (snappingLines.isEmpty()) {
         return y;
      }
      for (SnappingLine snappingLine : snappingLines) {
         snappingLine.drawLine(vg, lineWidth, false);
      }
      return snappingLines.get(0).getPosition();
   }

   private ArrayList<Float> getYSnappingLines() {
      ArrayList<Float> lines = new ArrayList<>();
      lines.add(UResolution.getScaledHeight() / 2.0F);
      for (Hud hud : HudCore.huds.values()) {
         if (hud.isEnabled() && !editingHuds.containsKey(hud)) {
            lines.add(hud.position.getValue().getY());
            lines.add(hud.position.getValue().getCenterY());
            lines.add(hud.position.getValue().getBottomY());
         }
      }
      return lines;
   }

   private void superSecretMethod(char charTyped) {
      superSecretString += charTyped;
      superSecretString = superSecretString.toLowerCase();
      if (!"blahaj".substring(0, superSecretString.length()).equals(superSecretString)
         && !"blåhaj".substring(0, superSecretString.length()).equals(superSecretString)
         && !"bigrat".substring(0, superSecretString.length()).equals(superSecretString)) {
         superSecretString = "";
         return;
      }
      if (!"blahaj".equals(superSecretString) && !"blåhaj".equals(superSecretString) && !"bigrat".equals(superSecretString)) {
         return;
      }

      String url;
      switch (superSecretString) {
         case "blahaj", "blåhaj" -> url = "https://blahaj.shop/api/random/image?" + UUID.randomUUID();
         case "bigrat" -> url = "https://bigrat.monster/media/bigrat.png";
         default -> {
            return;
         }
      }
      superSecretString = "";
      AtomicBoolean loaded = new AtomicBoolean();
      AssetHelper assets = AssetHelper.INSTANCE;
      NanoVGHelper.INSTANCE.setupAndDraw(vg -> loaded.set(assets.loadImage(vg, url, HudGui.class)));
      if (loaded.get()) {
         NVGAsset image = assets.getNVGImage(url);
         int width = image.getWidth();
         int height = image.getHeight();
         float scale = Math.min(300.0F / width, 300.0F / height);
         HudCore.huds.put(new HUD("bigrat", null), new ImageHud(url, width * scale, height * scale));
      }
   }

   private static class ImageHud extends Hud {
      private final String url;
      private final float width;
      private final float height;

      private ImageHud(String url, float width, float height) {
         this.url = url;
         this.width = width;
         this.height = height;
      }

      @Override
      public void draw(GuiGraphics context, UMatrixStack matrices, float x, float y, float scale, boolean example) {
         NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> NanoVGHelper.INSTANCE.drawImage(vg, url, x, y, width * scale, height * scale));
      }

      @Override
      public float getWidth(float scale, boolean example) {
         return width * scale;
      }

      @Override
      public float getHeight(float scale, boolean example) {
         return height * scale;
      }
   }
}
