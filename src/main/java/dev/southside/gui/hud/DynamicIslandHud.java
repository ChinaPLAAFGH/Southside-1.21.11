package dev.southside.gui.hud;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.asset.Image;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.Southside;
import dev.southside.module.impl.client.Watermark;
import dev.southside.module.impl.world.Scaffold;
import dev.southside.music.ImageCache;
import dev.southside.music.MusicController;
import dev.southside.music.netease.NeteaseClient;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;

public class DynamicIslandHud extends Hud {
   private static final float WIDTH = 320.0F;
   private static final float ROW_HEIGHT = 34.0F;
   private static final float GAP = 6.0F;
   private static final float BADGE_SIZE = 34.0F;
   private static final float TAB_WIDTH = 40.0F;
   private static final float TAB_HEIGHT = 22.0F;
   private static final float MUSIC_SIZE = 34.0F;
   private static final float MAIN_X = BADGE_SIZE + GAP + TAB_WIDTH + GAP;
   private static final float MUSIC_X = WIDTH - MUSIC_SIZE;
   private static final float MAIN_WIDTH = MUSIC_X - GAP - MAIN_X;

   private static final float CARD_GAP = 6.0F;
   private static final float CARD_WIDTH = 288.0F;
   private static final float CARD_RADIUS = 18.0F;
   private static final float CARD_ROWS_TOP = 31.0F;
   private static final float CARD_ROW_HEIGHT = 24.0F;
   private static final float CARD_BOTTOM_PADDING = 8.0F;
   private static final float CARD_OVERFLOW_HEIGHT = 18.0F;
   private static final float CARD_HEIGHT_ONE_ROW =
      CARD_ROWS_TOP + CARD_ROW_HEIGHT + CARD_BOTTOM_PADDING;
   private static final int MAX_PLAYER_ROWS = 4;

   private static final int ACCENT = 0xFF3B82F6;
   private static final int ACCENT_BRIGHT = 0xFF60A5FA;
   private static final int ACCENT_SOFT = 0xFFBFDBFE;
   private static final int PILL_BG = 0xF00F1726;
   private static final int PILL_BORDER = 0x2A60A5FA;
   private static final int TAB_ACTIVE_BG = 0xFF162A4D;
   private static final int TAB_ACTIVE_BORDER = 0x883B82F6;
   private static final int CARD_BG = 0xF20D1624;
   private static final int CARD_BORDER = 0x333B82F6;
   private static final int TEXT_PRIMARY = 0xFFF4F4F5;
   private static final int TEXT_SECONDARY = 0xFFA1A1AA;
   private static final int TEXT_MUTED = 0xFF8B8B96;
   private static final int MUSIC_ICON = 0xFFD4D4D8;
   private static final int DIVIDER = 0x1FFFFFFF;
   private static final int ROW_DIVIDER = 0x12FFFFFF;

   private static final PlayerRow PREVIEW_ROW = new PlayerRow("Player593", "--");

   public final Switch showPlayerList = new Switch("Player List", true);

   private float openProgress;
   private float expandVelocity;
   private long lastFrameNanos;
   private List<PlayerRow> playerRows = List.of();
   private int totalPlayers;
   private int overflowPlayers;
   private float cardHeight = CARD_HEIGHT_ONE_ROW;
   private boolean showInEditorPreview;

   public DynamicIslandHud(float x, float y, int positionAlignment, float scale) {
      super(x, y, positionAlignment, scale);
      if (position != null && position.getValue() != null) {
         position.getValue().setY(y);
      }
   }

   @Override
   public void preRender(boolean preview) {
      long now = System.nanoTime();
      float delta = lastFrameNanos == 0L
         ? 0.016F
         : Math.min(0.05F, (now - lastFrameNanos) / 1_000_000_000.0F);
      lastFrameNanos = now;

      boolean listEnabled = playerListEnabled();
      boolean expanded = preview ? listEnabled : listEnabled && isTabHeld();
      float target = expanded ? 1.0F : 0.0F;
      if (preview) {
         openProgress = target;
         expandVelocity = 0.0F;
      } else {
         if (showInEditorPreview) {
            openProgress = 0.0F;
            expandVelocity = 0.0F;
         }
         float remaining = delta;
         while (remaining > 0.0F) {
            float step = Math.min(remaining, 1.0F / 120.0F);
            float acceleration = (target - openProgress) * 360.0F - expandVelocity * 31.0F;
            expandVelocity += acceleration * step;
            openProgress += expandVelocity * step;
            remaining -= step;
         }
         if (Math.abs(target - openProgress) < 0.0008F && Math.abs(expandVelocity) < 0.01F) {
            openProgress = target;
            expandVelocity = 0.0F;
         }
         openProgress = Math.max(0.0F, Math.min(1.08F, openProgress));
      }

      if (preview) {
         if (listEnabled) {
            playerRows = List.of(PREVIEW_ROW);
            totalPlayers = 1;
            overflowPlayers = 0;
         } else {
            clearPlayers();
         }
      } else if (expanded) {
         capturePlayers();
      } else if (openProgress <= 0.001F) {
         clearPlayers();
      }
      showInEditorPreview = preview;
      cardHeight = computeCardHeight(playerRows.size(), overflowPlayers);
   }

   @Override
   public float getWidth(float scale, boolean preview) {
      return WIDTH * scale;
   }

   @Override
   public float getHeight(float scale, boolean preview) {
      if (!playerListEnabled()) {
         return ROW_HEIGHT * scale;
      }
      if (preview) {
         return (ROW_HEIGHT + CARD_GAP + CARD_HEIGHT_ONE_ROW) * scale;
      }
      float eased = easeOutCubic(clamp01(openProgress));
      float height = ROW_HEIGHT + (CARD_GAP + cardHeight) * eased;
      return height * scale;
   }

   @Override
   public void draw(GuiGraphics context, UMatrixStack matrices, float x, float y, float scale, boolean preview) {
      if (scale <= 0.0F) {
         return;
      }
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      renderer.setupAndDraw(true, vg -> drawIsland(renderer, vg, x, y, scale, preview));
   }

   private void drawIsland(NanoVGHelper renderer, long vg, float x, float y, float scale, boolean preview) {
      float progress = preview ? 1.0F : clamp01(openProgress);
      if (playerListEnabled() && playerRows != null && !playerRows.isEmpty() && progress > 0.001F) {
         drawPlayerCard(renderer, vg, x, y, scale, progress);
      }

      boolean listEnabled = playerListEnabled();
      float tabActive = preview
         ? (listEnabled ? 1.0F : 0.0F)
         : (listEnabled ? progress : 0.0F);
      drawBadge(renderer, vg, x, y, scale, preview);
      drawTabHint(renderer, vg, x + (BADGE_SIZE + GAP) * scale,
         y + (ROW_HEIGHT - TAB_HEIGHT) / 2.0F * scale, scale, tabActive);
      drawMainPill(renderer, vg, x + MAIN_X * scale, y, scale, preview);
      drawMusicButton(renderer, vg, x + MUSIC_X * scale, y, scale, preview);
   }

   private void drawBadge(NanoVGHelper renderer, long vg, float x, float y, float scale, boolean preview) {
      float size = BADGE_SIZE * scale;
      float half = size / 2.0F;
      float centerX = x + half;
      float centerY = y + half;
      renderer.drawDropShadow(vg, x, y, size, size, 10.0F * scale, 0.0F, half,
         new Color(37, 99, 235, 95));
      renderer.drawDropShadow(vg, x, y, size, size, 8.0F * scale, 0.0F, half,
         new Color(0, 0, 0, 70));
      renderer.drawCircle(vg, centerX, centerY, half, ACCENT);
      renderer.drawCircle(vg, centerX, centerY, Math.max(0.0F, half - 2.6F * scale), PILL_BG);

      String countText = Integer.toString(getBlockCount(preview));
      float fontSize = countText.length() <= 3
         ? 11.5F * scale
         : countText.length() == 4 ? 9.5F * scale : 8.0F * scale;
      renderer.drawCenteredText(vg, countText, centerX, centerY, TEXT_PRIMARY, fontSize, Fonts.SEMIBOLD);
   }

   private void drawTabHint(NanoVGHelper renderer, long vg, float x, float y, float scale, float active) {
      float width = TAB_WIDTH * scale;
      float height = TAB_HEIGHT * scale;
      float radius = height / 2.0F;
      int border = mixColor(PILL_BORDER, TAB_ACTIVE_BORDER, active);
      int fill = mixColor(PILL_BG, TAB_ACTIVE_BG, active);
      int text = mixColor(TEXT_SECONDARY, ACCENT_SOFT, active);
      if (active > 0.02F) {
         renderer.drawDropShadow(vg, x, y, width, height, 9.0F * scale, 0.0F, radius,
            new Color(37, 99, 235, Math.round(80.0F * active)));
      }
      drawBorderedPanel(renderer, vg, x, y, width, height, radius, border, fill, scale);
      renderer.drawCenteredText(vg, "TAB", x + width / 2.0F, y + height / 2.0F,
         text, 8.5F * scale, Fonts.SEMIBOLD);
   }

   private void drawMainPill(NanoVGHelper renderer, long vg, float x, float y, float scale, boolean preview) {
      float width = MAIN_WIDTH * scale;
      float height = ROW_HEIGHT * scale;
      float radius = height / 2.0F;
      float centerY = y + height / 2.0F;
      drawBorderedPanel(renderer, vg, x, y, width, height, radius, PILL_BORDER, PILL_BG, scale);

      String clientName = preview ? "LoveSense" : getClientName();
      String fpsText = (preview ? 853 : Math.max(0, client.getFps())) + " fps";
      String pingText = preview ? "0ms" : getPingText();

      float nameSize = 11.5F * scale;
      float statSize = 9.5F * scale;
      float iconSize = 16.0F * scale;
      float iconGap = 5.0F * scale;
      float nameGap = 8.0F * scale;
      float pingGap = 6.0F * scale;

      float measuredNameWidth = renderer.getTextWidth(vg, clientName, nameSize, Fonts.SEMIBOLD);
      float fpsWidth = renderer.getTextWidth(vg, fpsText, statSize, Fonts.SEMIBOLD);
      float pingWidth = renderer.getTextWidth(vg, pingText, statSize, Fonts.SEMIBOLD);
      float reserved = 12.0F * scale * 2.0F + iconSize + iconGap + nameGap + fpsWidth + pingGap + pingWidth;
      float maxNameWidth = Math.max(0.0F, width - reserved);
      float nameWidth = Math.min(measuredNameWidth, maxNameWidth);
      float contentWidth = iconSize + iconGap + nameWidth + nameGap + fpsWidth + pingGap + pingWidth;
      float contentX = x + (width - contentWidth) / 2.0F;

      renderer.drawSvg(vg, SVGs.SOUTHSIDE, contentX, centerY - iconSize / 2.0F,
         iconSize, iconSize, ACCENT_BRIGHT, 2.0F);

      float textX = contentX + iconSize + iconGap;
      if (measuredNameWidth <= maxNameWidth + 0.01F) {
         renderer.drawText(vg, clientName, textX, centerY, TEXT_PRIMARY, nameSize, Fonts.SEMIBOLD);
      } else {
         renderer.drawEllipsizedText(vg, clientName, textX, centerY, maxNameWidth,
            TEXT_PRIMARY, nameSize, Fonts.SEMIBOLD);
      }

      textX += nameWidth + nameGap;
      renderer.drawText(vg, fpsText, textX, centerY, TEXT_SECONDARY, statSize, Fonts.SEMIBOLD);
      textX += fpsWidth + pingGap;
      renderer.drawText(vg, pingText, textX, centerY, TEXT_SECONDARY, statSize, Fonts.SEMIBOLD);
   }

   private void drawMusicButton(NanoVGHelper renderer, long vg, float x, float y, float scale, boolean preview) {
      float size = MUSIC_SIZE * scale;
      float half = size / 2.0F;
      float centerX = x + half;
      float centerY = y + half;
      renderer.drawDropShadow(vg, x, y, size, size, 8.0F * scale, 0.0F, half,
         new Color(0, 0, 0, 70));
      renderer.drawCircle(vg, centerX, centerY, half, PILL_BG);
      renderer.drawHollowEllipse(vg, centerX, centerY, Math.max(0.0F, half - 1.0F * scale),
         Math.max(0.0F, half - 1.0F * scale), PILL_BORDER, 0.8F * scale);

      if (!preview) {
         Image cover = getCurrentCover();
         if (cover != null) {
            renderer.drawRoundImage(vg, cover, x, y, size, size, half);
            return;
         }
      }

      float iconSize = 15.0F * scale;
      renderer.drawSvg(vg, SVGs.Media.MUSIC, centerX - iconSize / 2.0F,
         centerY - iconSize / 2.0F, iconSize, iconSize, MUSIC_ICON, 2.0F);
   }

   private void drawPlayerCard(NanoVGHelper renderer, long vg, float x, float y, float scale, float progress) {
      float alpha = easeOutCubic(clamp01(progress * 1.35F));
      float contentReveal = easeOutCubic(clamp01(progress * 1.2F));
      float slide = (1.0F - contentReveal) * -10.0F * scale;
      float animatedWidth = CARD_WIDTH * (0.94F + 0.06F * contentReveal);
      float cardX = x + (WIDTH - animatedWidth) / 2.0F * scale;
      float cardY = y + (ROW_HEIGHT + CARD_GAP) * scale + slide;
      float cardW = animatedWidth * scale;
      float cardH = cardHeight * scale;
      float radius = CARD_RADIUS * scale;

      renderer.drawDropShadow(vg, cardX, cardY, cardW, cardH, 16.0F * scale, 0.0F,
         radius, new Color(15, 23, 42, Math.round(140.0F * alpha)));
      renderer.drawRoundedRect(vg, cardX, cardY, cardW, cardH,
         withAlpha(CARD_BORDER, alpha), radius);
      float inset = Math.max(1.0F, 0.8F * scale);
      renderer.drawRoundedRect(vg, cardX + inset, cardY + inset,
         Math.max(0.0F, cardW - inset * 2.0F), Math.max(0.0F, cardH - inset * 2.0F),
         withAlpha(CARD_BG, alpha), Math.max(0.0F, radius - inset));

      float paddingX = 14.0F * scale;
      float left = cardX + paddingX;
      float right = cardX + cardW - paddingX;
      float headerY = cardY + 17.5F * scale;
      float headerReveal = easeOutCubic(clamp01(progress * 1.5F));
      renderer.drawText(vg, "玩家列表 · " + totalPlayers, left, headerY,
         withAlpha(TEXT_SECONDARY, headerReveal), 10.0F * scale, Fonts.SEMIBOLD);

      float dividerY = cardY + 28.0F * scale;
      float dividerEnd = left + (right - left) * easeOutCubic(clamp01(progress * 1.25F));
      renderer.drawLine(vg, left, dividerY, dividerEnd, dividerY,
         Math.max(1.0F, 0.8F * scale), withAlpha(DIVIDER, alpha));

      float rowsTop = cardY + CARD_ROWS_TOP * scale;
      float rowHeight = CARD_ROW_HEIGHT * scale;
      float nameSize = 10.8F * scale;
      float pingSize = 9.5F * scale;
      for (int rowIndex = 0; rowIndex < playerRows.size(); rowIndex++) {
         PlayerRow row = playerRows.get(rowIndex);
         float rowReveal = easeOutCubic(clamp01((progress - 0.18F - rowIndex * 0.06F) / 0.5F));
         float rowAlpha = alpha * rowReveal;
         float rowTop = rowsTop + rowIndex * rowHeight;
         float rowCenter = rowTop + rowHeight / 2.0F + (1.0F - rowReveal) * 5.0F * scale;
         if (rowIndex > 0) {
            renderer.drawLine(vg, left, rowTop, right, rowTop,
               Math.max(1.0F, 0.7F * scale), withAlpha(ROW_DIVIDER, rowAlpha));
         }

         float pingWidth = renderer.getTextWidth(vg, row.ping(), pingSize, Fonts.SEMIBOLD);
         float pingX = right - pingWidth;
         float nameMaxWidth = Math.max(0.0F, pingX - left - 12.0F * scale);
         renderer.drawEllipsizedText(vg, row.name(), left, rowCenter, nameMaxWidth,
            withAlpha(TEXT_PRIMARY, rowAlpha), nameSize, Fonts.SEMIBOLD);
         renderer.drawText(vg, row.ping(), pingX, rowCenter,
            withAlpha(TEXT_MUTED, rowAlpha), pingSize, Fonts.SEMIBOLD);
      }

      if (overflowPlayers > 0) {
         float footerReveal = easeOutCubic(clamp01((progress - 0.38F) / 0.45F));
         float footerY = rowsTop + playerRows.size() * rowHeight + 9.0F * scale;
         renderer.drawText(vg, "还有 " + overflowPlayers + " 名玩家", left, footerY,
            withAlpha(TEXT_MUTED, alpha * footerReveal), 9.5F * scale, Fonts.REGULAR);
      }
   }

   private static void drawBorderedPanel(NanoVGHelper renderer, long vg, float x, float y,
                                         float width, float height, float radius, int border,
                                         int fill, float scale) {
      renderer.drawDropShadow(vg, x, y, width, height, 8.0F * scale, 0.0F, radius,
         new Color(0, 0, 0, 65));
      renderer.drawRoundedRect(vg, x, y, width, height, border, radius);
      float inset = Math.max(0.8F, 1.1F * scale);
      renderer.drawRoundedRect(vg, x + inset, y + inset,
         Math.max(0.0F, width - inset * 2.0F), Math.max(0.0F, height - inset * 2.0F),
         fill, Math.max(0.0F, radius - inset));
   }

   private boolean playerListEnabled() {
      return showPlayerList == null || showPlayerList.getValue();
   }

   private boolean isTabHeld() {
      return client != null
         && client.player != null
         && client.options != null
         && client.options.keyPlayerList != null
         && client.options.keyPlayerList.isDown();
   }

   private void clearPlayers() {
      playerRows = List.of();
      totalPlayers = 0;
      overflowPlayers = 0;
   }

   private void capturePlayers() {
      List<PlayerRow> loaded = new ArrayList<>();
      try {
         if (client.getConnection() != null) {
            for (PlayerInfo info : client.getConnection().getOnlinePlayers()) {
               if (info == null) {
                  continue;
               }
               String name = info.getProfile() != null && info.getProfile().name() != null
                  ? info.getProfile().name()
                  : "?";
               int latency = info.getLatency();
               String ping = latency >= 0 ? latency + "ms" : "--";
               loaded.add(new PlayerRow(name, ping));
            }
         }
      } catch (RuntimeException ignored) {
      }

      loaded.sort(Comparator.comparing(PlayerRow::name, String.CASE_INSENSITIVE_ORDER));
      totalPlayers = loaded.size();
      if (loaded.isEmpty()) {
         totalPlayers = 1;
         playerRows = List.of(PREVIEW_ROW);
         overflowPlayers = 0;
      } else if (loaded.size() > MAX_PLAYER_ROWS) {
         overflowPlayers = loaded.size() - MAX_PLAYER_ROWS;
         playerRows = List.copyOf(loaded.subList(0, MAX_PLAYER_ROWS));
      } else {
         overflowPlayers = 0;
         playerRows = List.copyOf(loaded);
      }
   }

   private int getBlockCount(boolean preview) {
      if (preview || client.player == null) {
         return 689;
      }
      try {
         Scaffold scaffold = Southside.INSTANCE.getModuleManager().findModuleByClass(Scaffold.class);
         if (scaffold != null) {
            return Math.max(0, scaffold.getBlockCountHotbar());
         }
      } catch (RuntimeException ignored) {
      }
      return 0;
   }

   private String getPingText() {
      if (client.player != null) {
         try {
            PlayerInfo info = client.player.getPlayerInfo();
            if (info != null && info.getLatency() >= 0) {
               return info.getLatency() + "ms";
            }
         } catch (RuntimeException ignored) {
         }
      }
      return "--";
   }

   private static String getClientName() {
      try {
         Watermark watermark = Southside.INSTANCE.getModuleManager().findModuleByClass(Watermark.class);
         if (watermark != null && watermark.clientName != null) {
            String name = watermark.clientName.getValue();
            if (name != null && !name.isBlank()) {
               return name.trim();
            }
         }
      } catch (RuntimeException ignored) {
      }
      return "LoveSense";
   }

   private static Image getCurrentCover() {
      try {
         NeteaseClient.Song song = MusicController.get().getCurrentSong();
         if (song != null) {
            return ImageCache.cover(song.coverUrl());
         }
      } catch (RuntimeException ignored) {
      }
      return null;
   }

   private static float computeCardHeight(int rows, int overflow) {
      int visibleRows = Math.max(1, rows);
      return CARD_ROWS_TOP + visibleRows * CARD_ROW_HEIGHT
         + (overflow > 0 ? CARD_OVERFLOW_HEIGHT : 0.0F) + CARD_BOTTOM_PADDING;
   }

   private static int mixColor(int from, int to, float progress) {
      float t = clamp01(progress);
      int a = Math.round(((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
      int r = Math.round(((from >>> 16) & 0xFF) + (((to >>> 16) & 0xFF) - ((from >>> 16) & 0xFF)) * t);
      int g = Math.round(((from >>> 8) & 0xFF) + (((to >>> 8) & 0xFF) - ((from >>> 8) & 0xFF)) * t);
      int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   private static float easeOutCubic(float progress) {
      float inverse = 1.0F - progress;
      return 1.0F - inverse * inverse * inverse;
   }

   private static float clamp01(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }

   private static int withAlpha(int color, float alpha) {
      int resultAlpha = Math.round(((color >>> 24) & 0xFF) * clamp01(alpha));
      return (color & 0x00FFFFFF) | (resultAlpha << 24);
   }

   private record PlayerRow(String name, String ping) {
   }
}
