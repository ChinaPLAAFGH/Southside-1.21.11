package cc.polyfrost.oneconfig.config.elements;

import dev.southside.utils.render.Glass;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigPageButton;
import cc.polyfrost.oneconfig.internal.assets.Colors;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.SearchUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class OptionSubcategory {
   private final String name;
   private final String category;
   public ArrayList<BasicOption> options = new ArrayList<>();
   public ArrayList<ConfigPageButton> topButtons = new ArrayList<>();
   public ArrayList<ConfigPageButton> bottomButtons = new ArrayList<>();
   private List<BasicOption> filteredOptions = new ArrayList<>();
   private int drawLastY;

   public OptionSubcategory(String name, String category) {
      this.name = name;
      this.category = category;
   }

   public String getName() {
      return this.name;
   }

   public int draw(long context, int x, int y, InputHandler input) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      String query = OneConfigGui.INSTANCE == null ? "" : OneConfigGui.INSTANCE.getSearchValue().toLowerCase().trim();
      boolean includeWholeGroup = query.isEmpty()
         || SearchUtils.isSimilar(this.category, query)
         || SearchUtils.isSimilar(this.name, query);
      this.filteredOptions = this.options.stream()
         .filter(option -> !option.isHidden() && (includeWholeGroup || SearchUtils.isSimilar(option.name, query)))
         .collect(Collectors.toList());
      List<ConfigPageButton> visibleTop = this.topButtons.stream()
         .filter(button -> matchesPageButton(includeWholeGroup, query, button))
         .collect(Collectors.toList());
      List<ConfigPageButton> visibleBottom = this.bottomButtons.stream()
         .filter(button -> matchesPageButton(includeWholeGroup, query, button))
         .collect(Collectors.toList());
      if (this.filteredOptions.isEmpty() && visibleTop.isEmpty() && visibleBottom.isEmpty()) {
         return 0;
      }

      int cursorY = y;
      if (!this.name.isEmpty()) {
         renderer.drawText(context, this.name, (float)x, (float)(y + 12), Colors.WHITE_90, 24.0F, Fonts.defaultFont);
         cursorY = y + 36;
      }
      for (ConfigPageButton button : visibleTop) {
         button.draw(context, x, cursorY, input);
         cursorY += button.getHeight() + 16;
      }
      if (!this.filteredOptions.isEmpty()) {
         int height = this.measureOptionsHeight();
         Glass.panel(context, (float)(x - 16), (float)cursorY, 1024.0F, (float)height, 20.0F,
                 Glass.Style.DARK, 1.0F, 0.0F);
         cursorY += 16;
      }

      this.drawLastY = cursorY;
      if (!this.filteredOptions.isEmpty()) {
         for (int index = 0; index < this.filteredOptions.size(); index++) {
            BasicOption option = this.filteredOptions.get(index);
            option.draw(context, x, cursorY, input);
            if (index + 1 < this.filteredOptions.size()) {
               BasicOption next = this.filteredOptions.get(index + 1);
               if (option.size == 1 && next.size == 1) {
                  next.draw(context, x + 512, cursorY, input);
                  cursorY += Math.max(option.getHeight(), next.getHeight()) + 16;
                  index++;
                  continue;
               }
            }
            cursorY += option.getHeight() + 16;
         }
         cursorY += 16;
      }
      for (ConfigPageButton button : visibleBottom) {
         button.draw(context, x, cursorY, input);
         cursorY += button.getHeight() + 16;
      }
      return cursorY - y;
   }

   private int measureOptionsHeight() {
      int height = 16;
      for (int index = 0; index < this.filteredOptions.size(); index++) {
         BasicOption option = this.filteredOptions.get(index);
         if (index + 1 < this.filteredOptions.size()) {
            BasicOption next = this.filteredOptions.get(index + 1);
            if (option.size == 1 && next.size == 1) {
               height += Math.max(option.getHeight(), next.getHeight()) + 16;
               index++;
               continue;
            }
         }
         height += option.getHeight() + 16;
      }
      return height;
   }

   public void drawLast(long context, int x, InputHandler input) {
      for (int index = 0; index < this.filteredOptions.size(); index++) {
         BasicOption option = this.filteredOptions.get(index);
         option.drawLast(context, x, this.drawLastY, input);
         if (index + 1 < this.filteredOptions.size()) {
            BasicOption next = this.filteredOptions.get(index + 1);
            if (option.size == 1 && next.size == 1) {
               next.drawLast(context, x + 512, this.drawLastY, input);
               this.drawLastY += Math.max(option.getHeight(), next.getHeight()) + 16;
               index++;
               continue;
            }
         }
         this.drawLastY += option.getHeight() + 16;
      }
   }

   private static boolean matchesPageButton(boolean includeWholeGroup, String query, ConfigPageButton button) {
      return !button.isHidden()
         && (includeWholeGroup || SearchUtils.isSimilar(button.name, query) || SearchUtils.isSimilar(button.description, query));
   }
}
