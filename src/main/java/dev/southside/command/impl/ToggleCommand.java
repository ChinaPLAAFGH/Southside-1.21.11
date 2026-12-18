package dev.southside.command.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.southside.command.Command;
import dev.southside.command.argument.ModuleArgumentType;
import dev.southside.module.Module;
import net.minecraft.commands.SharedSuggestionProvider;

public class ToggleCommand extends Command {
   public ToggleCommand() {
      super("toggle", "Toggle a module.", "t");
   }

   @Override
   public void build(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      builder.then(argument("module", ModuleArgumentType.getInstance()).executes(this::toggleModule));
   }

   private int toggleModule(CommandContext<SharedSuggestionProvider> context) {
      Module module = context.getArgument("module", Module.class);
      if (module == null) {
         this.sendChatPrefix("Module not found.");
         return SINGLE_SUCCESS;
      }
      module.setEnabled(!module.enabled.getValue());
      this.sendChatPrefix(module.getDisplayName() + " is " + (module.isEnabled() ? "enabled" : "disabled"));
      return SINGLE_SUCCESS;
   }
}
