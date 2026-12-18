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
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

public class PlayerEntityArgumentType implements ArgumentType<Player> {
   private static final DynamicCommandExceptionType PLAYER_NOT_FOUND = new DynamicCommandExceptionType(
      name -> Component.literal("Player with name " + name + " doesn't exist.")
   );
   private static final Collection<String> EXAMPLES = List.of("cao_jia_hao");

   public static PlayerEntityArgumentType playerEntity() {
      return new PlayerEntityArgumentType();
   }

   public static Player getPlayer(CommandContext<?> context) {
      return context.getArgument("player", Player.class);
   }

   @Override
   public Player parse(StringReader reader) throws CommandSyntaxException {
      String name = reader.readString();
      for (Player player : MinecraftInstance.client.level.players()) {
         if (player.getName().getString().equalsIgnoreCase(name)) {
            return player;
         }
      }
      throw PLAYER_NOT_FOUND.create(name);
   }

   @Override
   public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
      return SharedSuggestionProvider.suggest(
         MinecraftInstance.client.level.players().stream().map(player -> player.getName().getString()), builder
      );
   }

   @Override
   public Collection<String> getExamples() {
      return EXAMPLES;
   }
}
