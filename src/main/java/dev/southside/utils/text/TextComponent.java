package dev.southside.utils.text;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.net.URI;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public class TextComponent {
   public final TextContentSource content;
   public final List<TextComponent> children;
   public TextStyleBuilder style;

   public static TextComponent fromJson(JsonObject jsonObject) {
      TextContentSource textContentSource = TextContentSource.fromJson(jsonObject.get("1").getAsJsonObject());
      ArrayList<TextComponent> textComponents = new ArrayList<>();

      for (JsonElement jsonElement : jsonObject.get("2").getAsJsonArray()) {
         textComponents.add(fromJson(jsonElement.getAsJsonObject()));
      }

      TextStyleBuilder textStyleBuilder = TextStyleBuilder.fromJson(jsonObject.get("3").getAsJsonObject());
      return new TextComponent(textContentSource, textComponents, textStyleBuilder);
   }

   public static TextComponent ofDate(Date date) {
      return literal(date.toString());
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj != null && this.getClass() == obj.getClass()) {
         TextComponent textComponent = (TextComponent)obj;
         return Objects.equals(this.content, textComponent.content) && Objects.equals(this.children, textComponent.children) && Objects.equals(this.style, textComponent.style);
      } else {
         return false;
      }
   }

   public TextComponent appendFormat(String template, Object... arguments) {
      String formattedText = formatPlaceholders(template, arguments);
      return formattedText.isEmpty() ? this : this.appendChild(literal(formattedText));
   }

   public static TextComponent empty() {
      return ofContent(TextContentSource.EMPTY);
   }

   public Component toText() {
      MutableComponent mutableText = MutableComponent.create(this.content.toTextContent()).setStyle(this.style.toMinecraftStyle());

      for (TextComponent textComponent : this.children) {
         mutableText.append(textComponent.toText());
      }

      return mutableText;
   }

   public static TextComponent ofUuid(UUID uuid) {
      return literal(uuid.toString());
   }

   public static TextComponent literal(String text) {
      return ofContent(TextContentSource.of(text));
   }

   public TextStyleBuilder getStyle() {
      return this.style;
   }

   TextComponent(TextContentSource content, List<TextComponent> children, TextStyleBuilder style) {
      this.content = content;
      this.children = children;
      this.style = style;
   }

   public static TextComponent ofUri(URI uri) {
      return literal(uri.toString());
   }

   public String getPlainText() {
      StringBuilder text = new StringBuilder(this.content.getText());

      for (TextComponent child : this.children) {
         text.append(child.getPlainText());
      }

      return text.toString();
   }

   public TextContentSource getContent() {
      return this.content;
   }

   public TextComponent formatted(ChatFormatting formatting) {
      this.setStyle(this.getStyle().applyFormatting(formatting));
      return this;
   }

   public TextComponent color(int rgb) {
      this.setStyle(this.getStyle().withColor(rgb));
      return this;
   }

   public static TextComponent ofContent(TextContentSource content) {
      return new TextComponent(content, new ArrayList<>(), TextStyleBuilder.empty());
   }

   public TextComponent setStyle(TextStyleBuilder style) {
      this.style = style;
      return this;
   }

   public TextComponent copy() {
      return new TextComponent(this.getContent(), new ArrayList<>(this.getChildren()), this.getStyle());
   }

   public static String formatPlaceholders(String template, Object... arguments) {
      if (arguments.length == 0) {
         return template;
      }

      Matcher placeholders = Pattern.compile("\\{}").matcher(template);
      StringBuilder result = new StringBuilder();
      for (Object argument : arguments) {
         if (!placeholders.find()) {
            break;
         }
         placeholders.appendReplacement(result, Matcher.quoteReplacement(String.valueOf(argument)));
      }
      placeholders.appendTail(result);
      return result.toString();
   }
   public TextComponent color(ChatFormatting... formattings) {
      this.setStyle(this.getStyle().applyFormattings(formattings));
      return this;
   }

   @Override
   public int hashCode() {
      return Objects.hash(this.content, this.style, this.children);
   }

   public TextComponent appendChild(TextComponent child) {
      this.children.add(child);
      return this;
   }

   public TextComponent withStyle(TextStyleBuilder textStyleBuilder) {
      this.setStyle(textStyleBuilder.copyFrom(this.getStyle()));
      return this;
   }

   public List<TextComponent> getChildren() {
      return this.children;
   }

   public TextComponent shallowCopy() {
      return ofContent(this.getContent());
   }

   public static TextComponent ofNullable(String text) {
      return text != null ? literal(text) : empty();
   }
}
