package dev.southside.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Arrays;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.WorldCoordinate;
import net.minecraft.world.phys.Vec3;

public class Vec3ArgumentType implements ArgumentType<Vec3> {
   public static final Collection<String> examples = Arrays.asList("0 0 0", "~ ~ ~", "~0.5 ~1 ~-5");
   public static final Minecraft CLIENT = Minecraft.getInstance();

   public static Vec3ArgumentType getVec3Argument() {
      return new Vec3ArgumentType();
   }

   public static Vec3 getVec3FromContext(CommandContext<?> context, String argumentName) {
      return context.getArgument(argumentName, Vec3.class);
   }

   @Override
   public Vec3 parse(StringReader reader) throws CommandSyntaxException {
      int start = reader.getCursor();
      WorldCoordinate x = WorldCoordinate.parseInt(reader);
      readSeparator(reader, start);
      WorldCoordinate y = WorldCoordinate.parseInt(reader);
      readSeparator(reader, start);
      WorldCoordinate z = WorldCoordinate.parseInt(reader);
      return new Vec3(
         x.get(CLIENT.player.getX()),
         y.get(CLIENT.player.getY()),
         z.get(CLIENT.player.getZ())
      );
   }

   private static void readSeparator(StringReader reader, int start) throws CommandSyntaxException {
      if (!reader.canRead() || reader.peek() != ' ') {
         reader.setCursor(start);
         throw net.minecraft.commands.arguments.coordinates.Vec3Argument.ERROR_NOT_COMPLETE.createWithContext(reader);
      }
      reader.skip();
   }

   @Override
   public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
      if (context.getSource() instanceof SharedSuggestionProvider source) {
         var positions = source.getRelevantCoordinates();
         return SharedSuggestionProvider.suggestCoordinates(builder.getRemaining(), positions, builder, Commands.createValidator(this::parse));
      }
      return Suggestions.empty();
   }
}
