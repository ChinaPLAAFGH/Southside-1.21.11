package dev.southside.command.impl;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.southside.Southside;
import dev.southside.command.Command;
import dev.southside.render.ProgressBarOverlay;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.SharedSuggestionProvider;
import org.jetbrains.annotations.Nullable;

public class TestCommand extends Command {
   private static void animateProgress(int steps, ProgressBarOverlay.ProgressHandle handle) {
      for (int step = 1; step <= steps; step++) {
         if (!handle.isActive()) {
            return;
         }

         handle.update(step);

         try {
            Thread.sleep(200L);
         } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
            return;
         }
      }

      handle.complete();
   }

   @Override
   public void build(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
      builder.then(
         literal("progressbar").executes(this::showDemoProgressBar)
            .then(
               argument("steps", IntegerArgumentType.integer(1)).executes(this::startProgressBarWithSteps)
                  .then(argument("title", StringArgumentType.greedyString()).executes(this::startProgressBarWithTitle))
            )
      );
   }

   public TestCommand() {
      super("test", "Collection of small test helpers.");
   }

   private int showDemoProgressBar(CommandContext<SharedSuggestionProvider> context) {
      return this.startProgressBar(20, "Demo Task");
   }

   private int startProgressBar(int steps, @Nullable String title) {
      ProgressBarOverlay overlay = Southside.INSTANCE.getProgressBarOverlay();
      if (overlay == null) {
         this.sendChatErrorPlaceholder("Progress bar overlay is not ready yet.");
         return SINGLE_SUCCESS;
      }

      ProgressBarOverlay.ProgressHandle handle = overlay.show(steps, title);
      this.sendChatPrefix("Displaying demo progress bar (" + steps + " steps).");
      CompletableFuture.runAsync(() -> animateProgress(steps, handle));
      return SINGLE_SUCCESS;
   }

   private int startProgressBarWithSteps(CommandContext<SharedSuggestionProvider> context) {
      return this.startProgressBar(IntegerArgumentType.getInteger(context, "steps"), null);
   }

   private int startProgressBarWithTitle(CommandContext<SharedSuggestionProvider> context) {
      return this.startProgressBar(IntegerArgumentType.getInteger(context, "steps"), StringArgumentType.getString(context, "title"));
   }
}
