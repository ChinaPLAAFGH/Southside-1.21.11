package dev.southside.command.impl;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.southside.Southside;
import dev.southside.command.Command;
import dev.southside.command.argument.KeyArgumentType;
import dev.southside.command.argument.ModuleArgumentType;
import dev.southside.module.Module;
import java.util.List;
import net.minecraft.commands.SharedSuggestionProvider;

public class BindCommand extends Command {
   private static int bindModule(CommandContext<SharedSuggestionProvider> context) {
      Module module = context.getArgument("module", Module.class);
      KeyArgumentType.KeyInput key = context.getArgument("bind", KeyArgumentType.KeyInput.class);
      module.bind.getValue().clearKeys();
      module.bind.getValue().addKey(key.keyCode());
      module.sendChatPrefix("Bound module '" + module.getName() + "' to " + key.keyName());
      return SINGLE_SUCCESS;
   }

   @Override
   public void build(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      builder.then(literal("list").executes(this::listBinds));
      builder.then(argument("module", ModuleArgumentType.getInstance()).then(argument("bind", KeyArgumentType.create()).executes(BindCommand::bindModule)));
   }

   private int listBinds(CommandContext<SharedSuggestionProvider> context) {
      boolean foundBoundModule = false;

      for (Module module : Southside.INSTANCE.getModuleManager().getConfigModules()) {
         List<Integer> keys = module.getBind().getValue().getKeyBinds();
         if (!keys.isEmpty()) {
            int keyCode = keys.getFirst();
            if (keyCode != 0 && keyCode != -1) {
               this.sendChatPrefix("- {}: {}", module.getName(), InputConstants.getKey(new net.minecraft.client.input.KeyEvent(keyCode, 0, 0)).getDisplayName().getString());
               foundBoundModule = true;
            }
         }
      }

      if (!foundBoundModule) {
         this.sendChatPrefix("No modules are currently bound to any keys.");
      }

      return SINGLE_SUCCESS;
   }

   public BindCommand() {
      super("bind", "Bound a module to a key");
   }
}
