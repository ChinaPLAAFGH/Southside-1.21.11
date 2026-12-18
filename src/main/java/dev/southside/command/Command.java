package dev.southside.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import dev.southside.utils.ChatLogger;
import dev.southside.utils.MinecraftInstance;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.data.registries.VanillaRegistries;
import org.jetbrains.annotations.NotNull;

public abstract class Command implements ChatLogger, Comparable<Command>, MinecraftInstance {
   public static final CommandBuildContext REGISTRY_ACCESS = net.minecraft.commands.Commands.createValidationContext(
      VanillaRegistries.createLookup()
   );
   public static final int SINGLE_SUCCESS = com.mojang.brigadier.Command.SINGLE_SUCCESS;
   public final String name;
   public final String description;
   public final List<String> aliases = new ArrayList<>();

   public static LiteralArgumentBuilder<SharedSuggestionProvider> literal(String name) {
      return LiteralArgumentBuilder.literal(name);
   }

   public String getDescription() {
      return this.description;
   }

   public final void register(CommandDispatcher<SharedSuggestionProvider> dispatcher) {
      this.registerAlias(dispatcher, this.name);

      for (String alias : this.aliases) {
         this.registerAlias(dispatcher, alias);
      }
   }

   @Override
   public int compareTo(@NotNull Command other) {
      return this.name.compareTo(other.name);
   }

   public static <T> RequiredArgumentBuilder<SharedSuggestionProvider, T> argument(String name, ArgumentType<T> argumentType) {
      return RequiredArgumentBuilder.argument(name, argumentType);
   }

   public Command(String name, String description, String... aliases) {
      this.name = name;
      this.description = description;
      Collections.addAll(this.aliases, aliases);
   }

   public List<String> getAliases() {
      return this.aliases;
   }

   public void registerAlias(CommandDispatcher<SharedSuggestionProvider> dispatcher, String alias) {
      LiteralArgumentBuilder<SharedSuggestionProvider> builder = LiteralArgumentBuilder.literal(alias);
      this.build(builder);
      dispatcher.register(builder);
   }

   @Override
   public int hashCode() {
      return Objects.hash(this.name);
   }

   @Override
   public boolean equals(Object other) {
      if (this == other) {
         return true;
      } else if (other != null && this.getClass() == other.getClass()) {
         Command otherCommand = (Command)other;
         return Objects.equals(this.name, otherCommand.name);
      } else {
         return false;
      }
   }

   public String getName() {
      return this.name;
   }

   public abstract void build(LiteralArgumentBuilder<SharedSuggestionProvider> builder);

}
