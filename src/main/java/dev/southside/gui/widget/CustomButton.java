package dev.southside.gui.widget;

import cc.polyfrost.oneconfig.gui.animations.ColorAnimation;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import dev.southside.utils.render.Glass;
import java.awt.Color;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

public final class CustomButton extends AbstractButton {
   public static final NarrationProvider DEFAULT_NARRATION = Supplier::get;

   public final ColorAnimation palette = new ColorAnimation(
      new ColorPalette(new Color(32, 32, 32, 150).getRGB(), new Color(255, 255, 255, 100).getRGB(), new Color(21, 21, 21, 205).getRGB()), 200
   );
   public final ButtonPressListener pressAction;
   public final NarrationProvider narration;
   public final TextAlignment alignment;

   public CustomButton(int x, int y, int width, int height, TextAlignment alignment, Component text,
                       ButtonPressListener pressAction, NarrationProvider narration) {
      super(x, y, width, height, text);
      this.pressAction = pressAction;
      this.narration = narration;
      this.alignment = alignment;
   }

   public static ButtonBuilder create(Component text, ButtonPressListener pressAction, TextAlignment alignment) {
      return new ButtonBuilder(text, pressAction, alignment);
   }

   public static boolean isMouseOver(int x, int y, int width, int height, int mouseX, int mouseY) {
      return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
   }

   @Override
   protected void renderContents(GuiGraphics context, int mouseX, int mouseY, float delta) {
      if (!this.visible) {
         return;
      }

      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      ScissorHelper scissors = ScissorHelper.INSTANCE;
      int fontSize = Math.max(10, Math.round(this.height * 0.4F));
      float cornerRadius = this.height * 0.22F;
      int edgeMaskWidth = Math.max(6, Math.round(this.height * 0.3F));
      boolean hovered = isMouseOver(this.getX(), this.getY(), this.width, this.height, mouseX, mouseY);
      Glass.Style style = hovered || this.isFocused() ? Glass.Style.ACCENT : Glass.Style.DARK;
      float backgroundAlpha = this.active ? 1.0F : 0.55F;
      int textColor = this.active ? new Color(255, 255, 255, 190).getRGB() : new Color(255, 255, 255, 90).getRGB();
      renderer.setupAndDraw(true, vg -> {
         float textWidth = renderer.getTextWidth(vg, this.getMessage().getString(), fontSize, Fonts.REGULAR);
         Glass.control(vg, this.getX(), this.getY(), this.width, this.height, cornerRadius, style, backgroundAlpha);
         switch (this.alignment) {
            case LEFT:
               renderer.drawText(
                  vg, this.getMessage().getString(), this.getX() + this.height / 2.0F, this.getY() + this.height / 2.0F,
                  textColor, fontSize, Fonts.REGULAR
               );
               scissors.scissor(vg, this.getX(), this.getY(), edgeMaskWidth, this.height);
               Glass.control(vg, this.getX(), this.getY(), this.width, this.height, cornerRadius, style, backgroundAlpha);
               scissors.clearScissors(vg);
               break;
            case CENTER:
               renderer.drawCenteredText(
                  vg, this.getMessage().getString(), this.getX() + this.width / 2.0F, this.getY() + this.height / 2.0F,
                  textColor, fontSize, Fonts.REGULAR
               );
               break;
            case RIGHT:
               renderer.drawText(
                  vg, this.getMessage().getString(), (this.getX() + this.width) - this.height / 2.0F - textWidth,
                  this.getY() + this.height / 2.0F, textColor, fontSize, Fonts.REGULAR
               );
               scissors.scissor(vg, this.getX() + this.width - edgeMaskWidth, this.getY(), edgeMaskWidth, this.height);
               Glass.control(vg, this.getX(), this.getY(), this.width, this.height, cornerRadius, style, backgroundAlpha);
               scissors.clearScissors(vg);
         }
      });
   }

   private int getBackgroundColor(boolean hovered) {
      int backgroundColor = this.palette.getColor(hovered, this.isFocused());
      if (this.active) {
         return backgroundColor;
      }

      Color color = new Color(backgroundColor, true);
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.min(120, color.getAlpha() / 2)).getRGB();
   }


   @Override
   public void onPress(net.minecraft.client.input.InputWithModifiers input) {
      this.pressAction.onButtonPress(this);
   }

   @Override
   public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
      double mouseX = event.x(), mouseY = event.y();
      int button = event.button();
      if (this.active && this.visible && isMouseOver(this.getX(), this.getY(), this.width, this.height, (int)mouseX, (int)mouseY)) {
         this.onClick(event, doubleClick);
         return true;
      }
      return false;
   }

   @Override
   protected MutableComponent createNarrationMessage() {
      return this.narration.getNarrationText(() -> super.createNarrationMessage());
   }

   @Override
   protected void updateWidgetNarration(NarrationElementOutput builder) {
      this.defaultButtonNarrationText(builder);
   }

   public static class ButtonBuilder {
      public final Component text;
      public final ButtonPressListener pressAction;
      @Nullable
      public Tooltip tooltip;
      public int posX;
      public int posY;
      public int width = 150;
      public int height = 20;
      public TextAlignment alignment;
      public NarrationProvider narration = DEFAULT_NARRATION;

      public ButtonBuilder(Component text, ButtonPressListener pressAction, TextAlignment alignment) {
         this.text = text;
         this.pressAction = pressAction;
         this.alignment = alignment;
      }

      public ButtonBuilder tooltip(Tooltip tooltip) {
         this.tooltip = tooltip;
         return this;
      }

      public ButtonBuilder narration(NarrationProvider narration) {
         this.narration = narration;
         return this;
      }

      public ButtonBuilder width(int width) {
         this.width = width;
         return this;
      }

      public ButtonBuilder position(int x, int y) {
         this.posX = x;
         this.posY = y;
         return this;
      }

      public ButtonBuilder size(int width, int height) {
         this.width = width;
         this.height = height;
         return this;
      }

      public ButtonBuilder bounds(int x, int y, int width, int height) {
         return this.position(x, y).size(width, height);
      }

      public ButtonBuilder alignment(TextAlignment alignment) {
         this.alignment = alignment;
         return this;
      }

      public CustomButton build() {
         CustomButton button = new CustomButton(this.posX, this.posY, this.width, this.height, this.alignment, this.text, this.pressAction, this.narration);
         button.setTooltip(this.tooltip);
         return button;
      }
   }

   public interface ButtonPressListener {
      void onButtonPress(CustomButton button);
   }

   public interface NarrationProvider {
      MutableComponent getNarrationText(Supplier<MutableComponent> defaultNarration);
   }

   public enum TextAlignment {
      LEFT,
      CENTER,
      RIGHT
   }
}
