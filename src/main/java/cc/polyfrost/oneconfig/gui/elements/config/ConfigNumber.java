package cc.polyfrost.oneconfig.gui.elements.config;

import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import com.google.gson.internal.LazilyParsedNumber;
import cc.polyfrost.oneconfig.gui.elements.IFocusable;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.gui.elements.text.NumberInputField;
import java.lang.reflect.Field;

public class ConfigNumber extends BasicOption implements IFocusable {
   private final NumberInputField inputField;
   private final int size;

   public ConfigNumber(
      Field field, Object parent, String name, String description, String category, String subcategory,
      float min, float max, int step, int size
   ) {
      super(field, parent, name, description, category, subcategory, size);
      this.inputField = new NumberInputField(84, 32, 0.0F, min, max, (float)step);
      this.size = size;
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

   @Override
   protected boolean shouldDrawDescription() {
      return super.shouldDrawDescription() && !this.inputField.isToggled();
   }

   @Override
   public int getHeight() {
      return 32;
   }

   private void setValue(float value) {
      try {
         this.set(value);
      } catch (IllegalAccessException ignored) {
      }
   }

   @Override
   public void draw(long context, int x, int y, InputHandler input) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      float value = 0.0F;
      this.inputField.disable(!this.isEnabled());
      if (!this.isEnabled()) {
         renderer.setAlpha(context, 0.5F);
      }
      if (this.inputField.isToggled() || this.inputField.arrowsClicked()) {
         value = this.inputField.getCurrentValue();
      }
      if (this.inputField.isToggled() || this.inputField.arrowsClicked()) {
         this.setValue(value);
      }

      if (!this.inputField.isToggled()) {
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
         } catch (IllegalAccessException ignored) {
         }
      }
      if (!this.inputField.isToggled()) {
         this.inputField.setCurrentValue(value);
      }

      renderer.drawText(context, this.name, (float)x, (float)(y + 17), this.nameColor, 14.0F, Fonts.defaultFont);
      this.inputField.draw(context, (float)(x + (this.size != 1 ? 892 : 396)), (float)y, input);
      renderer.setAlpha(context, 1.0F);
   }
}
