package dev.southside.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.southside.utils.MinecraftInstance;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

public class PlayerListEntryArgumentType implements ArgumentType<PlayerInfo> {
   private static final DynamicCommandExceptionType PLAYER_NOT_FOUND = new DynamicCommandExceptionType(
      name -> Component.literal("Player list entry with name " + name + " doesn't exist.")
   );
   private static final Collection<String> EXAMPLES = List.of("cao_jia_hao");

   public static PlayerListEntryArgumentType playerListEntry() {
      return new PlayerListEntryArgumentType();
   }

   public static PlayerInfo getPlayerEntry(CommandContext<?> context) {
      return context.getArgument("player", PlayerInfo.class);
   }

   @Override
   public PlayerInfo parse(StringReader reader) throws CommandSyntaxException {
      String name = reader.readString();
      for (PlayerInfo entry : MinecraftInstance.client.getConnection().getOnlinePlayers()) {
         if (entry.getProfile().name().equalsIgnoreCase(name)) {
            return entry;
         }
      }
      throw PLAYER_NOT_FOUND.create(name);
   }

   @Override
   public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
      return SharedSuggestionProvider.suggest(
         MinecraftInstance.client.getConnection().getOnlinePlayers().stream().map(entry -> entry.getProfile().name()), builder
      );
   }

   @Override
   public Collection<String> getExamples() {
      return EXAMPLES;
   }
}
