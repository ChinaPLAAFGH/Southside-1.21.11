package dev.southside.command.impl;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.southside.Southside;
import dev.southside.command.Command;
import dev.southside.module.impl.render.TextReplace;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.SharedSuggestionProvider;

public final class TextReplaceCommand extends Command {
   private static final String NAME = "textreplace";
   private static final String REMOVE = "remove";
   public static final String REMOVE_ARGUMENT_PREFIX = "." + NAME + " " + REMOVE + " ";
   private static final ArgumentType<String> TEXT = TextReplaceCommand::readText;

   public TextReplaceCommand() {
      super(NAME, "Manages text replacement rules");
   }

   @Override
   public void build(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      builder.then(literal("add")
         .then(argument("before", TEXT)
            .then(argument("after", TEXT).executes(this::addReplacement))));
      builder.then(literal(REMOVE)
         .then(argument("before", TEXT)
            .suggests(this::suggestReplacements)
            .executes(this::removeReplacement)));
   }

   private static String readText(StringReader reader) throws CommandSyntaxException {
      if (reader.canRead() && StringReader.isQuotedStringStart(reader.peek())) {
         return reader.readQuotedString();
      }

      int start = reader.getCursor();
      while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
         reader.skip();
      }
      return reader.getString().substring(start, reader.getCursor());
   }

   private CompletableFuture<Suggestions> suggestReplacements(CommandContext<SharedSuggestionProvider> context, SuggestionsBuilder builder) {
      String remaining = builder.getRemaining();
      char quote = !remaining.isEmpty() && StringReader.isQuotedStringStart(remaining.charAt(0)) ? remaining.charAt(0) : '\0';
      for (String before : getModule().getReplacements().keySet()) {
         String completion = formatSuggestion(before, quote);
         if ((quote == '\0' ? before : completion).startsWith(remaining)) {
            builder.suggest(completion);
         }
      }
      return builder.buildFuture();
   }

   private static String formatSuggestion(String before, char quote) {
      if (quote == '\0' && !StringReader.isQuotedStringStart(before.charAt(0)) && before.chars().noneMatch(Character::isWhitespace)) {
         return before;
      }
      char delimiter = quote == '\0' ? '"' : quote;
      String escaped = before.replace("\\", "\\\\").replace(String.valueOf(delimiter), "\\" + delimiter);
      return delimiter + escaped + delimiter;
   }

   private int addReplacement(CommandContext<SharedSuggestionProvider> context) {
      String before = context.getArgument("before", String.class);
      if (before.isEmpty()) {
         this.sendChatError("Text to replace cannot be empty.");
         return 0;
      }
      String after = context.getArgument("after", String.class);
      try {
         getModule().putReplacement(before, after);
      } catch (IOException exception) {
         return this.reportSaveFailure(exception);
      }
      this.sendChatGray("Text replacement saved.");
      return SINGLE_SUCCESS;
   }

   private int removeReplacement(CommandContext<SharedSuggestionProvider> context) {
      String before = context.getArgument("before", String.class);
      try {
         if (!getModule().removeReplacement(before)) {
            this.sendChatError("No text replacement matches that source text.");
            return 0;
         }
      } catch (IOException exception) {
         return this.reportSaveFailure(exception);
      }
      this.sendChatGray("Text replacement removed.");
      return SINGLE_SUCCESS;
   }

   private int reportSaveFailure(IOException exception) {
      Southside.LOGGER.error("Failed to save TextReplace rules", exception);
      this.sendChatError("Could not save the text replacement change.");
      return 0;
   }

   private static TextReplace getModule() {
      return Southside.INSTANCE.getModuleManager().getModuleByClass(TextReplace.class);
   }
}
