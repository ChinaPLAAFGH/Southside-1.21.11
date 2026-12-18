package dev.southside.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

public class EnumStringArgumentType implements ArgumentType<String> {
   private static final DynamicCommandExceptionType INVALID_OPTION =
      new DynamicCommandExceptionType(value -> Component.literal(value + " is not a valid option."));
   private final Collection<String> allowedValues;

   public EnumStringArgumentType(Collection<String> allowedValues) {
      this.allowedValues = allowedValues;
   }

   public static String getEnumString(CommandContext<?> context, String argumentName) {
      return context.getArgument(argumentName, String.class);
   }

   @Override
   public Collection<String> getExamples() {
      return allowedValues;
   }

   @Override
   public String parse(StringReader reader) throws CommandSyntaxException {
      String value = reader.readUnquotedString();
      if (!allowedValues.contains(value)) {
         throw INVALID_OPTION.create(value);
      }
      return value;
   }

   @Override
   public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
      return SharedSuggestionProvider.suggest(allowedValues, builder);
   }

   @Override
   public String toString() {
      return "string()";
   }
}
