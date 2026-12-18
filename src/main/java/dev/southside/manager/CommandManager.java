package dev.southside.manager;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Lifecycle;
import dev.southside.Southside;
import dev.southside.command.Command;
import dev.southside.command.impl.BindCommand;
import dev.southside.command.impl.ConfigCommand;
import dev.southside.command.impl.FakePlayerCommand;
import dev.southside.command.impl.FriendCommand;
import dev.southside.command.impl.GotoCommand;
import dev.southside.command.impl.StickersCommand;
import dev.southside.command.impl.TestCommand;
import dev.southside.command.impl.TextReplaceCommand;
import dev.southside.command.impl.ToggleCommand;
import dev.southside.utils.MinecraftInstance;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.MappedRegistry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.jetbrains.annotations.NotNull;

public class CommandManager {
   public static CommandManager instance;
   public static final CommandManager.CommandRegistry commandRegistry = new CommandManager.CommandRegistry();
   public final CommandDispatcher<SharedSuggestionProvider> commandDispatcher = new CommandDispatcher<>();
   public final SharedSuggestionProvider commandSource = new ClientSuggestionProvider(null, MinecraftInstance.client, net.minecraft.server.permissions.PermissionSet.ALL_PERMISSIONS);
   public final List<Command> commands = new ArrayList<>();

   public void registerCommand(Command command) {
      this.commands.removeIf(existingCommand -> existingCommand.name.equals(command.name));
      command.register(this.commandDispatcher);
      this.commands.add(command);
   }

   public static CommandManager getInstance() {
      return instance;
   }

   public void init() {
      Southside.INSTANCE.getEventBus().registerListenerObject(this);
      this.registerCommand(new BindCommand());
      this.registerCommand(new ToggleCommand());
      this.registerCommand(new ConfigCommand());
      this.registerCommand(new GotoCommand());
      this.registerCommand(new FakePlayerCommand());
      this.registerCommand(new TestCommand());
      this.registerCommand(new StickersCommand());
      this.registerCommand(new FriendCommand());
      this.registerCommand(new TextReplaceCommand());
      this.commands.sort(Command::compareTo);
   }

   public void executeCommand(String input) throws CommandSyntaxException {
      this.commandDispatcher.execute(input, this.commandSource);
   }

   public CommandManager() {
      instance = this;
   }

   public Command findCommand(String name) {
      for (Command command : this.commands) {
         if (command.name.equals(name)) {
            return command;
         }
      }

      return null;
   }

   public static class CommandIterator implements Iterator<Command> {
      private final Iterator<Command> iterator = Southside.INSTANCE.getCommandManager().commands.iterator();

      @Override
      public Command next() {
         return this.iterator.next();
      }

      @Override
      public boolean hasNext() {
         return this.iterator.hasNext();
      }

      private CommandIterator() {
      }
   }

   public static class CommandRegistry extends MappedRegistry<Command> {
      @Override
      public int size() {
         return CommandManager.getInstance().commands.size();
      }

      @NotNull
      @Override
      public Iterator<Command> iterator() {
         return new CommandManager.CommandIterator();
      }

      public CommandRegistry() {
         super(ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath("southside", "commands")), Lifecycle.stable());
      }
   }
}
