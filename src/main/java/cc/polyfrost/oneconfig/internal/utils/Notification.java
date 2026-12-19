package cc.polyfrost.oneconfig.internal.utils;

import dev.southside.utils.render.Glass;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.ChainedAnimation;
import cc.polyfrost.oneconfig.gui.animations.ColorAnimation;
import cc.polyfrost.oneconfig.gui.animations.DummyAnimation;
import cc.polyfrost.oneconfig.gui.animations.EaseInOutQuad;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.renderer.asset.Icon;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import dev.southside.utils.MinecraftInstance;
import cc.polyfrost.oneconfig.libs.universal.UResolution;
import cc.polyfrost.oneconfig.utils.MathUtils;
import java.util.concurrent.Callable;
import org.jetbrains.annotations.Nullable;

public final class Notification {
   private static final float WIDTH = 314.0F;
   private static final float PROGRESS_HEIGHT = 5.0F;
   private final String title;
   private final String message;
   private final Icon icon;
   private final Animation animation;
   private final Callable<Float> progressBar;
   private final Runnable action;
   private final InputHandler input = new InputHandler();
   private final ColorAnimation backgroundPaint = new ColorAnimation(new ColorPalette(Colors.GRAY_800, Colors.GRAY_700, Colors.GRAY_900));
   private final ColorAnimation titlePaint = new ColorAnimation(new ColorPalette(Colors.WHITE_80, Colors.WHITE, Colors.WHITE));
   private final ColorAnimation messagePaint = new ColorAnimation(new ColorPalette(Colors.WHITE_60, Colors.WHITE_90, Colors.WHITE_90));
   private boolean hovered;
   private long measuredContext;
   private float measuredScale, messageHeight;

   public Notification(String title, String message, @Nullable Icon icon, float duration,
                       @Nullable Callable<Float> progressBar, @Nullable Runnable action) {
      this.title = title;
      this.message = message;
      this.icon = icon;
      this.animation = new ChainedAnimation(
         new EaseInOutQuad(250, 0.0F, 330.0F, false),
         progressBar != null ? new DummyAnimation(330.0F, () -> progressBar.call() >= 1.0F) : new DummyAnimation(330.0F, duration),
         new EaseInOutQuad(250, 330.0F, 0.0F, false)
      );
      this.progressBar = progressBar;
      this.action = action;
   }

   public float draw(long nvgContext, float bottom, float scale, float frameDelta) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      renderer.scale(nvgContext, scale, scale);
      this.input.scale(scale, scale);
      float x = (float)UResolution.getWindowWidth() / scale - this.animation.get(frameDelta);
      float textX = this.icon == null ? x + 16.0F : x + 64.0F;
      float textWidth = this.icon == null ? 268.0F : 220.0F;
      if (nvgContext != measuredContext || scale != measuredScale) {
         messageHeight = renderer.getWrappedStringHeight(nvgContext, message, textWidth, 12.0F, 1.0F, Fonts.REGULAR);
         measuredContext = nvgContext;
         measuredScale = scale;
      }
      float height = this.getHeight(messageHeight);
      float y = bottom - height;
      this.hovered = this.input.isAreaHovered(x, y, WIDTH, height);
      if (this.hovered && this.input.isClicked() && this.action != null) {
         this.action.run();
      }

      int backgroundColor = this.backgroundPaint.getColor(this.hovered, this.hovered && this.input.isMouseDown());
      int titleColor = this.titlePaint.getColor(this.hovered, this.hovered && this.input.isMouseDown());
      int messageColor = this.messagePaint.getColor(this.hovered, this.hovered && this.input.isMouseDown());
      Glass.panel(nvgContext, x, y, WIDTH, height, 8.0F,
              this.hovered ? Glass.Style.ACCENT : Glass.Style.DARK, 1.0F, 10.0F);
      if (this.icon != null) {
         float iconY = y + (height - (this.progressBar != null ? PROGRESS_HEIGHT : 0.0F)) / 2.0F - 16.0F;
         this.icon.draw(nvgContext, x + 16.0F, iconY, 32.0F, 32.0F, titleColor, scale);
      }
      renderer.drawText(nvgContext, this.title, textX, y + 30.0F, titleColor, 16.0F, Fonts.SEMIBOLD);
      renderer.drawWrappedString(nvgContext, this.message, textX, y + 46.0F, textWidth, messageColor, 12.0F, 1.0F, Fonts.REGULAR);
      if (this.progressBar != null) {
         this.drawProgressBar(nvgContext, renderer, x, y, height);
      }
      renderer.resetTransform(nvgContext);
      return height;
   }

   private void drawProgressBar(long nvgContext, NanoVGHelper renderer, float x, float y, float height) {
      try {
         ScissorHelper scissors = ScissorHelper.INSTANCE;
         float progress = MathUtils.clamp(this.progressBar.call());
         Scissor trackClip = scissors.scissor(nvgContext, x + WIDTH * progress,
            y + height - PROGRESS_HEIGHT, WIDTH * (1.0F - progress), PROGRESS_HEIGHT);
         int trackColor = MinecraftInstance.client.level != null ? Colors.GRAY_400 : Colors.PRIMARY_800;
         renderer.drawRoundedRect(nvgContext, x, y, WIDTH, height, Glass.withAlpha(trackColor, 0.35F), 8.0F);
         scissors.resetScissor(nvgContext, trackClip);

         float fillWidth = WIDTH * progress;
         float edgeInset = fillWidth < 2.5F || 311.5F * progress > 2.5F ? 0.0F : 2.5F;
         Scissor fillClip = scissors.scissor(nvgContext, x, y + height - PROGRESS_HEIGHT,
            fillWidth - edgeInset, PROGRESS_HEIGHT);
         int fillColor = MinecraftInstance.client.level != null ? Colors.WHITE : Colors.PRIMARY_500;
         renderer.drawRoundedRect(nvgContext, x, y, WIDTH, height, fillColor, 8.0F);
         scissors.resetScissor(nvgContext, fillClip);
         if (fillWidth >= 2.5F && 311.5F * progress - 2.5F <= 0.0F) {
            renderer.drawRoundedRect(nvgContext, x + 2.5F, y + height - PROGRESS_HEIGHT,
               Math.max(0.0F, fillWidth - PROGRESS_HEIGHT), PROGRESS_HEIGHT, Colors.PRIMARY_500, 2.5F);
         }
      } catch (Exception ignored) {
      }
   }

   private float getHeight(float messageHeight) {
      float height = 68.0F + messageHeight;
      if (this.progressBar != null) {
         height += PROGRESS_HEIGHT;
      }
      return height;
   }

   public boolean isFinished() {
      return this.animation.isFinished();
   }
}
