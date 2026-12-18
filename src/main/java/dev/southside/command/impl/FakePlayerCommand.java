package dev.southside.command.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.southside.command.Command;
import dev.southside.player.FakePlayerEntity;
import net.minecraft.commands.SharedSuggestionProvider;

public class FakePlayerCommand extends Command {
   private FakePlayerEntity fakePlayer;

   @Override
   public void build(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      builder.executes(this::toggleFakePlayer);
   }

   public FakePlayerCommand() {
      super("fakeplayer", "Spawn or remove a stationary fake player.");
   }

   private int toggleFakePlayer(CommandContext<SharedSuggestionProvider> context) {
      if (this.fakePlayer != null) {
         if (client.level != null) {
            this.fakePlayer.despawn();
         }

         this.fakePlayer = null;
         this.sendChatPrefix("Fake player removed.");
      } else if (client.player != null && client.level != null) {
         this.fakePlayer = new FakePlayerEntity(client.player, "fakeplayer", 20.0F, true);
         this.fakePlayer.spawned = true;
         this.fakePlayer.targeted = true;
         this.fakePlayer.spawn();
         this.fakePlayer.setDeltaMovement(0.0, 0.0, 0.0);
         this.sendChatPrefix("Spawned fake player 'fakeplayer'.");
      } else {
         this.sendChatErrorPlaceholder("You must be in a world to use this command.");
      }
      return SINGLE_SUCCESS;
   }
}
