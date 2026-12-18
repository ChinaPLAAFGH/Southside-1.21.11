package dev.southside.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.southside.Southside;
import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

public class ConfigArgumentType implements ArgumentType<String> {
   private static final ConfigArgumentType INSTANCE = new ConfigArgumentType();
   private static final DynamicCommandExceptionType UNKNOWN_CONFIG = new DynamicCommandExceptionType(
      name -> Component.literal("Config with name " + name + " doesn't exist.")
   );
   private ConfigArgumentType() {
   }

   public static ConfigArgumentType getInstance() {
      return INSTANCE;
   }

   public static String getConfigName(CommandContext<?> context) {
      return context.getArgument("config", String.class);
   }

   @Override
   public String parse(StringReader reader) throws CommandSyntaxException {
      String name = reader.readString();
      if (!Southside.INSTANCE.getConfigManager().configFileExists(name)) {
         throw UNKNOWN_CONFIG.create(name);
      }
      return name;
   }

   @Override
   public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
      try {
         return SharedSuggestionProvider.suggest(Southside.INSTANCE.getConfigManager().listConfigs(), builder);
      } catch (IOException e) {
         return Suggestions.empty();
      }
   }

   @Override
   public Collection<String> getExamples() {
      return List.of("default");
   }
}
