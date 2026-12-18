package dev.southside.command.impl;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.southside.Southside;
import dev.southside.command.Command;
import dev.southside.player.FriendManager;
import dev.southside.utils.ChatUtils;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

public class FriendCommand extends Command {
   public FriendCommand() {
      super("friend", "管理好友列表", "f");
   }

   @Override
   public void build(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      builder.executes(context -> this.listFriends());
      builder.then(literal("list").executes(context -> this.listFriends()));
      builder.then(literal("add").then(argument("name", StringArgumentType.word())
         .suggests(this::suggestOnlinePlayers)
         .executes(context -> this.addFriend(StringArgumentType.getString(context, "name")))));
      builder.then(literal("del").then(argument("name", StringArgumentType.word())
         .suggests(this::suggestFriends)
         .executes(context -> this.removeFriend(StringArgumentType.getString(context, "name")))));
   }

   private int listFriends() {
      FriendManager manager = Southside.INSTANCE.getFriendManager();
      if (manager.friends.isEmpty()) {
         this.printFriendMessage("好友列表为空。", null);
      } else {
         this.printFriendMessage("好友列表 (" + manager.friends.size() + "):", null);
         manager.friends.stream().sorted(String.CASE_INSENSITIVE_ORDER)
            .forEach(name -> this.printFriendText(this.buildFriendLine(name)));
      }

      if (client.getConnection() != null) {
         List<String> onlinePlayers = this.getAddablePlayers(manager).toList();
         if (!onlinePlayers.isEmpty()) {
            this.printFriendMessage("在线玩家，可点击添加:", null);
            onlinePlayers.forEach(name -> this.printFriendText(this.buildAddableLine(name)));
         }
      }
      return SINGLE_SUCCESS;
   }

   private int addFriend(String name) {
      FriendManager manager = Southside.INSTANCE.getFriendManager();
      if (manager.friends.contains(name)) {
         this.printFriendMessage(name + " 已经在好友列表中。", ChatFormatting.RED);
      } else {
         manager.addFriend(name);
         this.printFriendMessage("已添加好友: " + name, ChatFormatting.GRAY);
      }
      return SINGLE_SUCCESS;
   }

   private int removeFriend(String name) {
      FriendManager manager = Southside.INSTANCE.getFriendManager();
      if (!manager.friends.contains(name)) {
         this.printFriendMessage("好友不存在: " + name, ChatFormatting.RED);
      } else {
         manager.removeFriend(name);
         this.printFriendMessage("已删除好友: " + name, ChatFormatting.GRAY);
      }
      return SINGLE_SUCCESS;
   }

   private CompletableFuture<Suggestions> suggestOnlinePlayers(CommandContext<SharedSuggestionProvider> context, SuggestionsBuilder builder) {
      if (client.getConnection() == null) {
         return Suggestions.empty();
      }
      FriendManager manager = Southside.INSTANCE.getFriendManager();
      return SharedSuggestionProvider.suggest(this.getAddablePlayers(manager), builder);
   }

   private CompletableFuture<Suggestions> suggestFriends(CommandContext<SharedSuggestionProvider> context, SuggestionsBuilder builder) {
      FriendManager manager = Southside.INSTANCE.getFriendManager();
      return SharedSuggestionProvider.suggest(manager.friends.stream().sorted(String.CASE_INSENSITIVE_ORDER), builder);
   }

   private Stream<String> getAddablePlayers(FriendManager manager) {
      return client.getConnection().getOnlinePlayers().stream()
         .map(PlayerInfo::getProfile)
         .map(GameProfile::name)
         .filter(name -> name != null && !name.isBlank())
         .filter(name -> !(client.player != null && name.equalsIgnoreCase(client.player.getName().getString())))
         .filter(name -> !manager.friends.contains(name))
         .sorted(String.CASE_INSENSITIVE_ORDER);
   }

   private MutableComponent buildFriendLine(String name) {
      return Component.empty()
         .append(Component.literal("- ").withStyle(ChatFormatting.GRAY))
         .append(Component.literal(name).withStyle(ChatFormatting.GREEN))
         .append(Component.literal(" "))
         .append(this.makeClickButton("删除", ChatFormatting.RED, ".friend del " + name, "点击删除好友 " + name));
   }

   private MutableComponent buildAddableLine(String name) {
      return Component.empty()
         .append(Component.literal("- ").withStyle(ChatFormatting.GRAY))
         .append(Component.literal(name).withStyle(ChatFormatting.WHITE))
         .append(Component.literal(" "))
         .append(this.makeClickButton("添加", ChatFormatting.GREEN, ".friend add " + name, "点击添加好友 " + name));
   }

   private MutableComponent makeClickButton(String label, ChatFormatting color, String command, String tooltip) {
      return Component.literal("[" + label + "]").setStyle(Style.EMPTY.withColor(color)
         .withClickEvent(new ClickEvent.RunCommand(command))
         .withHoverEvent(new HoverEvent.ShowText(Component.literal(tooltip))));
   }

   private void printFriendMessage(String message, ChatFormatting color) {
      if (Minecraft.getInstance().gui != null) {
         ChatComponent chatHud = Minecraft.getInstance().gui.getChat();
         MutableComponent prefix = Component.empty().append(ChatUtils.chatPrefix);
         MutableComponent text = Component.literal(message);
         if (color != null) {
            text.setStyle(Style.EMPTY.withColor(color));
         }
         chatHud.addMessage(prefix.append(text));
      }
   }

   private void printFriendText(Component text) {
      if (text != null && Minecraft.getInstance().gui != null) {
         Minecraft.getInstance().gui.getChat().addMessage(Component.empty().append(ChatUtils.chatPrefix).append(text));
      }
   }
}
