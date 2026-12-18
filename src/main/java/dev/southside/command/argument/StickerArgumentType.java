package dev.southside.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.southside.Southside;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.SharedSuggestionProvider;

public class StickerArgumentType implements ArgumentType<String> {
   private static final StickerArgumentType INSTANCE = new StickerArgumentType();

   public static StickerArgumentType getInstance() {
      return INSTANCE;
   }

   @Override
   public Collection<String> getExamples() {
      return List.of("sh1t.gif", "example.png");
   }

   @Override
   public String parse(StringReader reader) {
      return reader.readUnquotedString();
   }

   @Override
   public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
      return SharedSuggestionProvider.suggest(Southside.INSTANCE.getStickerManager().getStickerNames(), builder);
   }

   private StickerArgumentType() {
   }
}
