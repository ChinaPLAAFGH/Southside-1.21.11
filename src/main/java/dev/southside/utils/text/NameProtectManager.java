package dev.southside.utils.text;

import dev.southside.Southside;
import dev.southside.orbit.EventHandler;
import dev.southside.event.Stage;
import dev.southside.event.events.ServerSessionResetEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.impl.render.HUD;
import dev.southside.module.impl.render.NameProtect;
import dev.southside.module.impl.render.TextReplace;
import dev.southside.utils.MinecraftInstance;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

public final class NameProtectManager implements MinecraftInstance {
   private static final Map<String, String> SERVER_RANK_REPLACEMENTS = Map.of(
      "\ue0f8", "[VIP1]", "\ue0f9", "[VIP2]", "\ue0fa", "[VIP3]", "\ue0fb", "[VIP4]",
      "\ue0fc", "[VIP5]", "\ue0fd", "[VIP6]", "\ue0fe", "[VIP7]", "\ue0ff", "[VIP8]"
   );
   private static final int GRAY_COLOR = ChatFormatting.GRAY.getColor();
   private static volatile long revision;
   private static volatile ReplacementState state = new ReplacementState(List.of(), List.of());
   private final TextReplace textReplace;
   private List<TextReplacement> nameReplacements = List.of();
   private List<TextReplacement> customReplacements = List.of();
   private Map<String, String> lastCustomRules = Map.of();
   private int lastCustomColor;
   private int lastHash;

   private NameProtectManager(TextReplace textReplace) {
      this.textReplace = textReplace;
   }

   public static void initialize() {
      TextReplace textReplace = Southside.INSTANCE.getModuleManager().getModuleByClass(TextReplace.class);
      NameProtectManager manager = new NameProtectManager(textReplace);
      manager.refreshCustomReplacements();
      manager.publishReplacements();
      Southside.INSTANCE.getEventBus().subscribe(manager);
   }

   private boolean refreshCustomReplacements() {
      Map<String, String> rules = this.textReplace.isEnabled() ? this.textReplace.getReplacements() : Map.of();
      int color = rules.isEmpty() ? 0 : this.textReplace.replacementColor.getValue().getRGB();
      if (rules == this.lastCustomRules && color == this.lastCustomColor) {
         return false;
      }
      this.lastCustomRules = rules;
      this.lastCustomColor = color;
      this.customReplacements = rules.entrySet().stream()
         .map(rule -> coloredReplacement(rule.getKey(), rule.getValue(), color))
         .toList();
      return true;
   }

   private boolean refreshNameReplacements() {
      HUD hud = Southside.INSTANCE.getModuleManager().getModuleByClass(HUD.class);
      NameProtect nameProtect = Southside.INSTANCE.getModuleManager().getModuleByClass(NameProtect.class);
      String serverReplacement = hud.serverReplaceTo.getValue();
      boolean enabled = nameProtect.isEnabled();
      String replacementName = nameProtect.replacementName.getValue();
      int replacementColor = nameProtect.replacementColor.getValue().getRGB();
      String playerName = client.player.getGameProfile().name();
      int currentHash = Objects.hash(serverReplacement, enabled, replacementName, replacementColor, playerName);

      if (currentHash == this.lastHash && !this.nameReplacements.isEmpty()) {
         return false;
      }
      this.lastHash = currentHash;
      List<TextReplacement> updated = new ArrayList<>();
      updated.add(new TextReplacement("布吉岛", serverReplacement, List.of()));
      if (enabled && !playerName.isEmpty()) {
         updated.add(coloredReplacement(playerName, replacementName, replacementColor));
      }
      SERVER_RANK_REPLACEMENTS.forEach((source, replacement) -> updated.add(serverRankReplacement(source, replacement)));
      this.nameReplacements = List.copyOf(updated);
      return true;
   }

   private void publishReplacements() {
      state = new ReplacementState(this.customReplacements, this.nameReplacements);
      revision++;
   }

   /** Changes when a new visual-order sequence must be made under different name/custom rules. */
   public static long revision() {
      return revision;
   }

   private static List<TextReplacement> combineRules(List<TextReplacement> custom, List<TextReplacement> names) {
      if (custom.isEmpty()) {
         return names;
      }
      if (names.isEmpty()) {
         return custom;
      }
      List<TextReplacement> combined = new ArrayList<>(custom);
      combined.addAll(names);
      return List.copyOf(combined);
   }

   private static TextReplacement coloredReplacement(String source, String replacement, int color) {
      return new TextReplacement(source, replacement, List.of(new ColorRange(0, replacement.length() - 1, color)));
   }

   private static TextReplacement serverRankReplacement(String source, String replacement) {
      return new TextReplacement(source, replacement, List.of(
         new ColorRange(0, 0, GRAY_COLOR),
         new ColorRange(1, replacement.length() - 2, ChatFormatting.GREEN.getColor()),
         new ColorRange(replacement.length() - 1, replacement.length() - 1, GRAY_COLOR)
      ));
   }

   public static FormattedCharSequence withReplacements(FormattedCharSequence text) {
      return text == null || text instanceof TextReplacer ? text : new TextReplacer(text);
   }

   public static String applyCachedReplacements(String text) {
      ReplacementState current = state;
      return text != null && !text.isEmpty() && !current.rules().isEmpty()
         ? current.cache().computeIfAbsent(text, input -> applyReplacements(input, current.rules())) : text;
   }

   public static String applyReplacements(String text) {
      return applyReplacements(text, state.rules());
   }

   private static String applyReplacements(String text, List<TextReplacement> rules) {
      StringBuilder result = new StringBuilder();
      char[] characters = text.toCharArray();
      boolean formattingCode = false;
      int index = 0;

      while (index < characters.length) {
         char character = characters[index++];
         if (character == '\u00a7') {
            formattingCode = true;
            result.append(character);
         } else if (formattingCode) {
            formattingCode = false;
            result.append(character);
         } else {
            boolean replaced = false;
            for (TextReplacement replacement : rules) {
               int matchedLength = matchReplacementLength(replacement.source(), characters, index - 1);
               if (matchedLength == -1) {
                  continue;
               }
               index += matchedLength - 1;
               result.append(replacement.replacement());
               replaced = true;
               break;
            }
            if (!replaced) {
               result.append(character);
            }
         }
      }
      return result.toString();
   }

   private static int matchReplacementLength(String source, char[] characters, int startIndex) {
      if (source.isEmpty()) {
         return -1;
      }
      int inputIndex = startIndex;
      int sourceIndex = 0;
      boolean formattingCode = false;

      while (sourceIndex < source.length()) {
         if (inputIndex > characters.length - 1) {
            return -1;
         }
         char character = characters[inputIndex++];
         if (character == '\u00a7') {
            formattingCode = true;
         } else if (formattingCode) {
            formattingCode = false;
         } else if (character != source.charAt(sourceIndex++)) {
            return -1;
         }
      }
      return inputIndex - startIndex;
   }

   @EventHandler
   public void onServerSessionReset(ServerSessionResetEvent event) {
      this.nameReplacements = List.of();
      this.lastHash = 0;
      this.publishReplacements();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (event.getState() != Stage.PRE) {
         return;
      }
      boolean changed = this.refreshCustomReplacements();
      if (client != null && client.player != null && client.level != null) {
         changed |= this.refreshNameReplacements();
      }
      if (changed) {
         this.publishReplacements();
      }
   }

   private record ReplacementState(
      List<TextReplacement> customRules, List<TextReplacement> nameRules, List<TextReplacement> rules, Map<String, String> cache
   ) {
      private ReplacementState(List<TextReplacement> customRules, List<TextReplacement> nameRules) {
         this(customRules, nameRules, combineRules(customRules, nameRules), new ConcurrentHashMap<>());
      }
   }

   private record ColorRange(int firstIndex, int lastIndex, int color) {
   }

   private record TextReplacement(String source, String replacement, List<ColorRange> colorRanges, int[] sourceCodePoints) {
      private TextReplacement(String source, String replacement, List<ColorRange> colorRanges) {
         this(source, replacement, colorRanges, source.codePoints().toArray());
      }
   }

   private record StyledGlyph(Style style, int codePoint) {
   }

   private static final class TextReplacer implements FormattedCharSequence {
      private final FormattedCharSequence original;
      private final List<TextReplacement> nameRules;
      private volatile RenderedText rendered;

      private TextReplacer(FormattedCharSequence original) {
         this.original = original;
         this.nameRules = state.nameRules();
      }

      // Cached chat lines retain their name protection and use the current custom rules.
      @Override
      public boolean accept(FormattedCharSink visitor) {
         ReplacementState active = state;
         RenderedText current = this.rendered;
         if (current == null || current.customRules() != active.customRules()) {
            List<TextReplacement> rules = this.nameRules == active.nameRules()
               ? active.rules() : combineRules(active.customRules(), this.nameRules);
            current = new RenderedText(active.customRules(), replace(this.original, rules));
            this.rendered = current;
         }
         return current.text().accept(visitor);
      }

      private static FormattedCharSequence replace(FormattedCharSequence text, List<TextReplacement> rules) {
         if (rules.isEmpty()) {
            return text;
         }
         List<StyledGlyph> sourceGlyphs = new ArrayList<>();
         text.accept((index, style, codePoint) -> {
            sourceGlyphs.add(new StyledGlyph(style, codePoint));
            return true;
         });

         List<StyledGlyph> glyphs = new ArrayList<>();
         boolean matched = false;
         int index = 0;
         while (index < sourceGlyphs.size()) {
            StyledGlyph glyph = sourceGlyphs.get(index);
            int matchedLength = replaceAt(rules, sourceGlyphs, index, glyph.style(), glyphs);
            if (matchedLength > 0) {
               matched = true;
               index += matchedLength;
            } else {
               glyphs.add(glyph);
               index++;
            }
         }
         return matched ? visitor -> acceptGlyphs(glyphs, visitor) : text;
      }

      private static TextColor findColor(int index, List<ColorRange> colors) {
         for (ColorRange range : colors) {
            if (index >= range.firstIndex() && index <= range.lastIndex()) {
               return TextColor.fromRgb(range.color());
            }
         }
         return null;
      }

      private static int replaceAt(List<TextReplacement> rules, List<StyledGlyph> sourceGlyphs, int startIndex, Style style, List<StyledGlyph> output) {
         for (TextReplacement replacement : rules) {
            int[] source = replacement.sourceCodePoints();
            if (source.length == 0 || source.length > sourceGlyphs.size() - startIndex) {
               continue;
            }
            boolean matches = true;
            for (int offset = 0; offset < source.length; offset++) {
               if (sourceGlyphs.get(startIndex + offset).codePoint() != source[offset]) {
                  matches = false;
                  break;
               }
            }
            if (!matches) {
               continue;
            }

            String value = replacement.replacement();
            for (int colorIndex = 0; colorIndex < value.length();) {
               int codePoint = value.codePointAt(colorIndex);
               TextColor color = findColor(colorIndex, replacement.colorRanges());
               output.add(new StyledGlyph(color == null ? style : style.withColor(color), codePoint));
               colorIndex += Character.charCount(codePoint);
            }
            return source.length;
         }
         return 0;
      }

      private static boolean acceptGlyphs(List<StyledGlyph> glyphs, FormattedCharSink visitor) {
         int index = 0;
         for (StyledGlyph glyph : glyphs) {
            if (!visitor.accept(index, glyph.style(), glyph.codePoint())) {
               return false;
            }
            index++;
         }
         return true;
      }

      private record RenderedText(List<TextReplacement> customRules, FormattedCharSequence text) {
      }
   }
}
