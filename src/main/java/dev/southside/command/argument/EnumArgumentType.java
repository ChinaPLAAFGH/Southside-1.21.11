package dev.southside.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

public class EnumArgumentType<T extends Enum<T>> implements ArgumentType<T> {
   private static final DynamicCommandExceptionType INVALID_VALUE = new DynamicCommandExceptionType(
      value -> Component.literal(value + " is not a valid argument.")
   );
   public T[] enumConstants;

   public EnumArgumentType(T exampleValue) {
      this.enumConstants = exampleValue.getDeclaringClass().getEnumConstants();
   }

   public static <T extends Enum<T>> EnumArgumentType<T> create(T exampleValue) {
      return new EnumArgumentType<>(exampleValue);
   }

   public static <T extends Enum<T>> T getEnumArgument(CommandContext<?> context, String argumentName, T exampleValue) {
      return context.getArgument(argumentName, exampleValue.getDeclaringClass());
   }

   @Override
   public T parse(StringReader reader) throws CommandSyntaxException {
      String input = reader.readString();
      for (T value : this.enumConstants) {
         if (value.toString().equals(input)) {
            return value;
         }
      }
      throw INVALID_VALUE.create(input);
   }

   @Override
   public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
      return SharedSuggestionProvider.suggest(Arrays.stream(this.enumConstants).map(Enum::toString), builder);
   }
}
