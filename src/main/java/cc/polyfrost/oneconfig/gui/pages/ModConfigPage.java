package cc.polyfrost.oneconfig.gui.pages;

import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.config.elements.OptionCategory;
import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.config.elements.OptionSubcategory;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.utils.SearchUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class ModConfigPage extends Page {
   private final OptionPage page;
   private final List<BasicButton> categories = new ArrayList<>();
   private String selectedCategory;
   private int totalSize = 724;
   private final boolean base;
   private int categoryY;

   public ModConfigPage(OptionPage page) {
      this(page, false);
   }

   public ModConfigPage(OptionPage page, boolean base) {
      super(page.name);
      this.page = page;
      this.base = base;
      if (page.categories.isEmpty()) {
         return;
      }
      this.selectedCategory = page.categories.keySet().iterator().next();
      if (page.categories.size() < 2) {
         return;
      }
      for (String category : page.categories.keySet()) {
         BasicButton button = new BasicButton(0, 32, category, ColorPalette.SECONDARY);
         button.setClickAction(() -> this.switchCategory(category));
         button.setToggleable(true);
         if (category.equals(this.selectedCategory)) {
            button.setToggled(true);
         }
         this.categories.add(button);
      }
   }

   public OptionPage getPage() {
      return this.page;
   }

   public String getSelectedCategory() {
      return this.selectedCategory;
   }

   @Override
   public int getMaxScrollHeight() {
      return this.totalSize;
   }

   @Override
   public boolean isBase() {
      return this.base;
   }

   public void switchCategory(String category) {
      if (this.page.categories.containsKey(category)) {
         this.selectedCategory = category;
         for (BasicButton button : this.categories) {
            if (!button.getText().equals(category)) {
               button.setToggled(false);
               this.scrollTarget = 0.0F;
               this.scrollAnimation = null;
            }
         }
         OneConfigGui.INSTANCE.closeColorSelector();
      }
   }

   private List<OptionSubcategory> getSubcategories() {
      String query = OneConfigGui.INSTANCE.getSearchValue();
      if (query.isEmpty()) {
         return this.page.categories.isEmpty() ? List.of() : this.page.categories.get(this.selectedCategory).subcategories;
      }

      List<OptionSubcategory> matches = new ArrayList<>();
      for (Map.Entry<String, OptionCategory> entry : this.page.categories.entrySet()) {
         if (SearchUtils.isSimilar(entry.getKey(), query)) {
            matches.addAll(entry.getValue().subcategories);
            continue;
         }
         for (OptionSubcategory subcategory : entry.getValue().subcategories) {
            if (SearchUtils.isSimilar(subcategory.getName(), query)) {
               matches.add(subcategory);
            } else {
               for (BasicOption option : subcategory.options) {
                  if (SearchUtils.isSimilar(option.name, query)) {
                     matches.add(subcategory);
                     break;
                  }
               }
            }
         }
      }
      return matches;
   }

   @Override
   public void draw(long context, int x, int y, InputHandler input) {
      if (this.page.categories.isEmpty()) {
         return;
      }
      ScissorHelper scissors = ScissorHelper.INSTANCE;
      int cursorY = y + (this.page.categories.size() != 1 ? 64 : 16) + this.categoryY;
      List<OptionSubcategory> subcategories = this.getSubcategories();
      for (OptionSubcategory subcategory : subcategories) {
         cursorY += subcategory.draw(context, x + 30, cursorY, input);
      }
      scissors.save();
      scissors.clearScissors(context);
      for (OptionSubcategory subcategory : subcategories) {
         subcategory.drawLast(context, x + 30, input);
      }
      scissors.restore(context);
      this.totalSize = cursorY - y;
   }

   @Override
   public int drawStatic(long context, int x, int y, InputHandler input) {
      this.categoryY = 0;
      if (this.categories.size() <= 1) {
         return 0;
      }
      int buttonX = x + 16;
      int additionalHeight = 0;
      boolean searching = !OneConfigGui.INSTANCE.getSearchValue().trim().isEmpty();
      for (BasicButton button : this.categories) {
         if (button.getWidth() == 0) {
            button.setWidth(
               (int)(Math.ceil(NanoVGHelper.INSTANCE.getTextWidth(context, button.getText(), 12.0F, Fonts.defaultFont) / 8.0F) * 8.0 + 16.0)
            );
         }
         if (buttonX + button.getWidth() >= x + 1024 - 16) {
            buttonX = x + 16;
            additionalHeight += 48;
            this.categoryY += 48;
         }
         if (searching) {
            boolean match = SearchUtils.isSimilar(button.getText(), OneConfigGui.INSTANCE.getSearchValue());
            boolean selected = button.isToggled();
            button.setToggled(match);
            button.draw(context, (float)buttonX, (float)(y + 16 + additionalHeight), input);
            buttonX += button.getWidth() + 16;
            button.setToggled(selected);
         } else {
            button.draw(context, (float)buttonX, (float)(y + 16 + additionalHeight), input);
            buttonX += button.getWidth() + 16;
         }
      }
      return 60 + additionalHeight;
   }

   private void forEachOption(Consumer<BasicOption> action) {
      if (!this.page.categories.isEmpty()) {
         for (OptionSubcategory subcategory : this.getSubcategories()) {
            for (BasicOption option : subcategory.options) {
               action.accept(option);
            }
         }
      }
   }

   @Override
   public void onMouseClicked(double mouseX, double mouseY, int button) {
      this.forEachOption(option -> option.onMouseClicked(mouseX, mouseY, button));
   }

   @Override
   public void onMouseReleased(double mouseX, double mouseY, int button) {
      this.forEachOption(option -> option.onMouseReleased(mouseX, mouseY, button));
   }

   @Override
   public void onKeyPressed(int keyCode) {
      this.forEachOption(option -> option.onKeyPressed(keyCode));
   }

   @Override
   public void onCharTyped(int character) {
      this.forEachOption(option -> option.onCharTyped(character));
   }

   @Override
   public void finishUpAndClose() {
      this.page.owner.config.save();
      OneConfigGui.INSTANCE.closeColorSelector();
      for (OptionSubcategory subcategory : this.getSubcategories()) {
         for (BasicOption option : subcategory.options) {
            option.finishUpAndClose();
         }
      }
   }
}
