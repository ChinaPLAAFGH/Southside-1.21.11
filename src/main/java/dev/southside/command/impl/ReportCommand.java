package dev.southside.command.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.southside.command.Command;
import dev.southside.utils.AutoReport;
import net.minecraft.commands.SharedSuggestionProvider;

public class ReportCommand extends Command {
   public ReportCommand() {
      super("report", "Report a player");
   }

   private static int reportPlayer(CommandContext<SharedSuggestionProvider> context) {
      String playerName = StringArgumentType.getString(context, "player_name");
      AutoReport.startReport(playerName);
      return SINGLE_SUCCESS;
   }

   @Override
   public void build(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      builder.then(argument("player_name", StringArgumentType.word()).executes(ReportCommand::reportPlayer));
   }
}
