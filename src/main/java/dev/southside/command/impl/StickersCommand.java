package dev.southside.command.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.southside.Southside;
import dev.southside.command.Command;
import dev.southside.command.argument.StickerArgumentType;
import dev.southside.render.StickerManager;
import java.util.List;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

public class StickersCommand extends Command {
   private int disableSticker(CommandContext<SharedSuggestionProvider> context) {
      Southside.INSTANCE.getStickerManager().clearSelection();
      this.sendMessage("§7Sticker disabled");
      return SINGLE_SUCCESS;
   }

   private int listStickers(CommandContext<SharedSuggestionProvider> context) {
      StickerManager stickerManager = Southside.INSTANCE.getStickerManager();
      List<String> names = stickerManager.getStickerNames();
      if (names.isEmpty()) {
         this.sendMessage("§cNo stickers found. Place .png/.gif files in Southside-nextgen/stickers/");
      } else {
         this.sendMessage("§eAvailable stickers (" + names.size() + "):");
         String selectedName = stickerManager.getSelectedStickerName();

         for (String name : names) {
            if (name.equals(selectedName)) {
               this.sendMessage("§a  ▶ " + name + " §7(active)");
            } else {
               this.sendMessage("§7  • " + name);
            }
         }
      }

      return SINGLE_SUCCESS;
   }

   private int reloadStickers(CommandContext<SharedSuggestionProvider> context) {
      Southside.INSTANCE.getStickerManager().reload();
      List<String> names = Southside.INSTANCE.getStickerManager().getStickerNames();
      this.sendMessage("§aReloaded! Found " + names.size() + " sticker(s)");
      return SINGLE_SUCCESS;
   }

   private int useSticker(CommandContext<SharedSuggestionProvider> context) {
      String name = context.getArgument("name", String.class).trim();
      StickerManager stickerManager = Southside.INSTANCE.getStickerManager();
      List<String> names = stickerManager.getStickerNames();
      if (names.contains(name)) {
         stickerManager.selectSticker(name);
         this.sendMessage("§aSticker set to: §f" + name);
      } else {
         this.sendMessage("§cSticker not found: §f" + name);
         this.sendMessage("§7Use .stickers list to see available stickers");
      }

      return SINGLE_SUCCESS;
   }

   private void sendMessage(String message) {
      if (client.player != null) {
         client.player.displayClientMessage(Component.literal(message), false);
      }
   }

   public StickersCommand() {
      super("stickers", "Manage HUD stickers", "sticker");
   }

   private int printUsage(CommandContext<SharedSuggestionProvider> context) {
      this.sendMessage("§eUsage:");
      this.sendMessage("§7  .stickers list §8- List available stickers");
      this.sendMessage("§7  .stickers use <name> §8- Show a sticker");
      this.sendMessage("§7  .stickers off §8- Hide current sticker");
      this.sendMessage("§7  .stickers reload §8- Reload stickers folder");
      return SINGLE_SUCCESS;
   }

   @Override
   public void build(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      builder.executes(this::printUsage);
      builder.then(literal("list").executes(this::listStickers));
      builder.then(literal("use").then(argument("name", StickerArgumentType.getInstance()).executes(this::useSticker)));
      builder.then(literal("off").executes(this::disableSticker));
      builder.then(literal("reload").executes(this::reloadStickers));
   }
}
