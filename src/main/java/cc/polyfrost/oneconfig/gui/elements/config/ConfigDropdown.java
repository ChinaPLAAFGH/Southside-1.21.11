package cc.polyfrost.oneconfig.gui.elements.config;

import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.gui.animations.ColorAnimation;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.Scissor;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.EaseOutQuad;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.gui.elements.text.TextInputField;
import cc.polyfrost.oneconfig.platform.Platform;
import java.awt.Color;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class ConfigDropdown extends BasicOption {
   private final String[] originalOptions;
   private final List<String> options;
   private final ColorAnimation backgroundColor = new ColorAnimation(ColorPalette.SECONDARY);
   private final ColorAnimation atomColor = new ColorAnimation(new ColorPalette(Colors.PRIMARY_600, Colors.PRIMARY_500, Colors.PRIMARY_500));
   private final ColorAnimation colorAnimation = new ColorAnimation(new ColorPalette(Colors.GRAY_400_80, Colors.GRAY_400, Colors.GRAY_400), 200);
   private final TextInputField textInputField;
   private boolean opened;
   private Scissor inputScissor;
   private Animation scrollAnimation;
   private float scrollTarget;
   private long scrollTime;
   private boolean mouseWasDown;
   private boolean dragging;
   private float yStart;
   private float scroll;
   private InputHandler inputHandler;

   public ConfigDropdown(Field field, Object parent, String name, String description,
                         String category, String subcategory, int size, String[] options) {
      super(field, parent, name, description, category, subcategory, size);
      this.originalOptions = options;
      this.options = new ArrayList<>(options.length);
      this.options.addAll(Arrays.asList(options));
      this.textInputField = new TextInputField(size != 1 ? 640 : 256, 32, "Search...", false, false, SVGs.SEARCH_SM, 12.0F);
   }

   @Override
   public void drawLast(long nvgContext, int x, int y, InputHandler renderContext) {
      super.drawLast(nvgContext, x, y, renderContext);
      if (!this.opened) {
         this.finishUpAndClose(false);
         return;
      }
      if (this.dragging) {
         renderContext.blockAllInput();
      }

      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      boolean narrow = this.size == 1;
      int contentX = x + (narrow ? 224 : 352);
      int width = narrow ? 256 : 640;
      boolean headerHovered = renderContext.isAreaHovered(contentX, y, width, 32.0F, true);
      this.textInputField.setErrored(this.options.isEmpty());
      if (headerHovered && Platform.getMousePlatform().isButtonDown(0)) {
         renderer.setAlpha(nvgContext, 0.8F);
      }
      this.textInputField.draw(nvgContext, contentX, y, renderContext);
      if (this.options.isEmpty()) {
         return;
      }

      renderer.setAlpha(nvgContext, 1.0F);
      renderer.drawRoundedRect(nvgContext, contentX, y + 40, width,
         Math.min(this.options.size(), 10) * 32 + 8, Colors.GRAY_700, 12.0F);
      renderer.drawHollowRoundRect(nvgContext, contentX - 1, y + 39, width + 2,
         Math.min(this.options.size(), 10) * 32 + 10, new Color(204, 204, 204, 77).getRGB(), 12.0F, 1.0F);
      ScissorHelper scissors = ScissorHelper.INSTANCE;
      Scissor clip = null;
      if (this.options.size() > 10) {
         clip = scissors.scissor(nvgContext, contentX, y + 40, width, 328.0F);
      }

      float visibleHeight = Math.min(this.options.size(), 10) * 32 + 8;
      boolean listHovered = renderContext.isAreaHovered(contentX, y + 40, width, visibleHeight, true);
      if (this.opened && listHovered) {
         renderContext.blockDWheel();
      }
      this.scroll = this.scrollAnimation != null ? this.scrollAnimation.get() : this.scrollTarget;
      float contentHeight = this.options.size() * 32 + 8;
      float thumbHeight = visibleHeight / contentHeight * visibleHeight;
      this.updateScroll(renderContext, visibleHeight, contentHeight);
      this.drawRows(nvgContext, contentX, y, width, narrow, renderContext);

      if (clip != null) {
         scissors.resetScissor(nvgContext, clip);
      }
      if (this.dragging && renderContext.isClicked(true)) {
         this.dragging = false;
         renderContext.stopBlockingInput();
      }
      this.drawScrollbar(nvgContext, contentX + width - 4, y, thumbHeight, visibleHeight, contentHeight, renderContext);
      if (listHovered && this.opened) {
         renderContext.blockDWheel();
      }
   }

   private void updateScroll(InputHandler renderContext, float visibleHeight, float contentHeight) {
      float scrollDelta = (float)renderContext.getDWheel(true);
      if (scrollDelta != 0.0F) {
         this.scrollTarget += scrollDelta;
         this.animateScroll(visibleHeight, contentHeight);
         this.scrollTime = System.currentTimeMillis();
      } else if (this.scrollAnimation != null && this.scrollAnimation.isFinished()) {
         this.scrollAnimation = null;
      }
   }

   private void animateScroll(float visibleHeight, float contentHeight) {
      if (this.scrollTarget > 0.0F) {
         this.scrollTarget = 0.0F;
      } else if (this.scrollTarget < -contentHeight + visibleHeight) {
         this.scrollTarget = -contentHeight + visibleHeight;
      }
      this.scrollAnimation = new EaseOutQuad(150, this.scroll, this.scrollTarget, false);
   }

   private void drawRows(long nvgContext, int x, int y, int width, boolean narrow, InputHandler renderContext) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      float rowY = y + 44 + this.scroll;
      for (String option : this.options) {
         int color = Colors.WHITE_80;
         boolean hovered = renderContext.isAreaHovered(x, rowY, narrow ? 252.0F : 640.0F, narrow ? 32.0F : 36.0F, true);
         if (hovered && Platform.getMousePlatform().isButtonDown(0)) {
            renderer.drawRoundedRect(nvgContext, x + 4, rowY + 2.0F, width - 8, 28.0F, Colors.PRIMARY_700_80, 8.0F);
         } else if (hovered) {
            renderer.drawRoundedRect(nvgContext, x + 4, rowY + 2.0F, width - 8, 28.0F, Colors.PRIMARY_700, 8.0F);
            color = Colors.WHITE;
         }
         if (narrow) {
            this.selectOptionOnClick(option, hovered, renderContext);
         }
         renderer.drawText(nvgContext, option, x + 16, rowY + 18.0F, color, 14.0F, Fonts.defaultFont);
         if (!narrow) {
            this.selectOptionOnClick(option, hovered, renderContext);
         }
         rowY += 32.0F;
      }
   }

   private void selectOptionOnClick(String option, boolean hovered, InputHandler renderContext) {
      if (!hovered || !renderContext.isClicked(!this.dragging)) {
         return;
      }
      try {
         this.set(Arrays.asList(this.originalOptions).indexOf(option));
      } catch (IllegalAccessException ignored) {
      }
      this.opened = false;
      this.backgroundColor.setPalette(ColorPalette.SECONDARY);
      renderContext.unblockDWheel();
      if (this.inputScissor != null && !this.dragging) {
         renderContext.stopBlock(this.inputScissor);
      }
   }

   private void drawScrollbar(long nvgContext, int x, int y, float thumbHeight,
                              float visibleHeight, float contentHeight, InputHandler renderContext) {
      if (thumbHeight >= visibleHeight) {
         return;
      }
      float thumbOffset = this.scroll / contentHeight * (visibleHeight - 8.0F) - 45.0F;
      boolean leftButtonDown = Platform.getMousePlatform().isButtonDown(0);
      boolean hovered = renderContext.isAreaHovered(x, y - thumbOffset, 12.0F, (int)thumbHeight - 5, true);
      boolean recentlyScrolled = System.currentTimeMillis() - this.scrollTime < 1000L;
      if (hovered && leftButtonDown && !this.mouseWasDown) {
         this.yStart = renderContext.mouseY();
         this.dragging = true;
      }
      this.mouseWasDown = leftButtonDown;
      if (this.dragging) {
         this.scrollTarget = -(renderContext.mouseY() - this.yStart) * contentHeight / visibleHeight;
         this.animateScroll(visibleHeight, contentHeight);
      }
      int color = this.colorAnimation.getColor(hovered || recentlyScrolled, this.dragging);
      NanoVGHelper.INSTANCE.drawRoundedRect(nvgContext, x, y - thumbOffset, 4.0F, thumbHeight - 5.0F, color, 4.0F);
   }

   @Override
   public void draw(long nvgContext, int x, int y, InputHandler renderContext) {
      this.inputHandler = renderContext;
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      if (!this.isEnabled()) {
         renderer.setAlpha(nvgContext, 0.5F);
      }
      renderer.drawText(nvgContext, this.name, x, y + 16, this.nameColor, 14.0F, Fonts.defaultFont);
      int contentX = x + (this.size == 1 ? 224 : 352);
      int width = this.size == 1 ? 256 : 640;
      boolean hovered = renderContext.isAreaHovered(contentX, y, width, 32.0F) && this.isEnabled();
      if (hovered && renderContext.isClicked() || this.isOutsideClick(x, y, renderContext)) {
         this.opened = !this.opened;
         if (!this.opened) {
            renderContext.unblockDWheel();
            renderContext.stopBlockingInput();
            if (this.inputScissor != null) {
               renderContext.stopBlock(this.inputScissor);
            }
         } else {
            this.inputScissor = renderContext.blockAllInput();
            this.textInputField.onClick();
            this.refreshFilteredOptions();
         }
         this.backgroundColor.setPalette(this.opened ? ColorPalette.PRIMARY : ColorPalette.SECONDARY);
      }

      if (!this.opened) {
         int selectedIndex = 0;
         try {
            selectedIndex = (Integer)this.get();
         } catch (IllegalAccessException ignored) {
         }
         if (hovered && Platform.getMousePlatform().isButtonDown(0)) {
            renderer.setAlpha(nvgContext, 0.8F);
         }
         int color = this.backgroundColor.getColor(hovered, hovered && Platform.getMousePlatform().isButtonDown(0));
         renderer.drawRoundedRect(nvgContext, contentX, y, width, 32.0F, color, 12.0F);
         renderer.drawText(nvgContext, this.originalOptions[selectedIndex], contentX + 12, y + 16, Colors.WHITE_80, 14.0F, Fonts.defaultFont);
         renderer.drawRoundedRect(nvgContext, contentX + width - 28, y + 4, 24.0F, 24.0F,
            this.atomColor.getColor(hovered, false), 8.0F);
         renderer.drawSvg(nvgContext, SVGs.DROPDOWN_LIST, contentX + width - 28, y + 4, 24.0F, 24.0F);
         renderer.setAlpha(nvgContext, 1.0F);
      }
   }

   private boolean isOutsideClick(int x, int y, InputHandler renderContext) {
      return this.opened && renderContext.isClicked(!this.dragging)
         && (this.size == 1 && !renderContext.isAreaHovered(x + 224, y + 40, 256.0F, this.options.size() * 32, true)
          || this.size == 2 && !renderContext.isAreaHovered(x + 352, y + 40, 640.0F, this.options.size() * 32, true));
   }

   private void refreshFilteredOptions() {
      this.options.clear();
      String query = this.textInputField.getInput().toLowerCase(Locale.ENGLISH);
      for (String option : this.originalOptions) {
         if (option.toLowerCase(Locale.ENGLISH).contains(query)) {
            this.options.add(option);
         }
      }
   }

   @Override
   protected boolean shouldDrawDescription() {
      return super.shouldDrawDescription() && !this.opened;
   }

   @Override
   public void onMouseClicked(double mouseX, double mouseY, int button) {
      if (this.isEnabled() && this.opened) {
         this.textInputField.onClick(button);
      }
   }

   @Override
   public void onMouseReleased(double mouseX, double mouseY, int button) {
      if (this.isEnabled() && this.opened) {
         this.textInputField.onMouseReleased(button);
      }
   }

   @Override
   public void onCharTyped(int character) {
      super.onCharTyped(character);
      this.textInputField.charTyped(character);
      if (this.opened) {
         this.refreshFilteredOptions();
      }
   }

   @Override
   public void onKeyPressed(int keyCode) {
      super.onKeyPressed(keyCode);
      this.textInputField.keyPressed(keyCode);
      if (this.opened) {
         this.refreshFilteredOptions();
      }
   }

   private void finishUpAndClose(boolean unblock) {
      super.finishUpAndClose();
      this.textInputField.setInput("");
      this.scroll = 0.0F;
      this.scrollTarget = 0.0F;
      this.scrollTime = 0L;
      this.scrollAnimation = null;
      if (unblock && this.inputHandler != null) {
         this.inputHandler.unblockDWheel();
         this.inputHandler.stopBlockingInput();
      }
   }

   @Override
   public void finishUpAndClose() {
      super.finishUpAndClose();
      this.finishUpAndClose(true);
   }

   @Override
   public int getHeight() {
      return 32;
   }
}
