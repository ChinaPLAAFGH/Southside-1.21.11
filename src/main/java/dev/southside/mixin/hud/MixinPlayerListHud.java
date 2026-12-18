package dev.southside.mixin.hud;

import dev.southside.Southside;
import dev.southside.module.impl.misc.AntiBot;
import dev.southside.module.impl.misc.Teams;
import dev.southside.module.impl.render.NameProtect;
import dev.southside.player.FriendManager;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin({PlayerTabOverlay.class})
public abstract class MixinPlayerListHud {
   @Redirect(
      method = {"Lnet/minecraft/client/gui/components/PlayerTabOverlay;render(Lnet/minecraft/client/gui/GuiGraphics;ILnet/minecraft/world/scores/Scoreboard;Lnet/minecraft/world/scores/Objective;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;getNameForDisplay(Lnet/minecraft/client/multiplayer/PlayerInfo;)Lnet/minecraft/network/chat/Component;"
      )
   )
   private Component renderPlayerNameWithTags(PlayerTabOverlay playerListHud, PlayerInfo entry) {
      Component playerName = playerListHud.getNameForDisplay(entry);
      Southside southside = Southside.INSTANCE;
      Minecraft client = Minecraft.getInstance();
      if (southside == null || client == null) {
         return playerName;
      }

      FriendManager friendManager = southside.getFriendManager();
      UUID uuid = entry.getProfile() != null ? entry.getProfile().id() : null;
      String profileName = entry.getProfile() != null ? entry.getProfile().name() : null;
      Player player = client.level != null && uuid != null ? client.level.getPlayerByUUID(uuid) : null;
      boolean bot = player != null && AntiBot.isBot(player);
      boolean friend = friendManager != null && profileName != null && friendManager.friends.contains(profileName);
      boolean teammate = player != null && Teams.isTeammate(player);
      if (!bot && !friend && !teammate) {
         return playerName;
      }

      MutableComponent taggedName = Component.empty();
      if (bot) {
         taggedName.append(Component.literal("[Bot] ").withStyle(ChatFormatting.RED));
      }
      if (friend) {
         taggedName.append(Component.literal("[Friend] ").withStyle(ChatFormatting.GREEN));
      }
      if (teammate) {
         taggedName.append(Component.literal("[Team] ").withStyle(ChatFormatting.GREEN));
      }
      return taggedName.append(playerName.copy());
   }
}
