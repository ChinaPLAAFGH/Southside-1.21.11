package dev.southside.mixin.misc;

import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.suggestion.Suggestions;
import dev.southside.manager.CommandManager;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.CommandSuggestions.SuggestionsList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.commands.SharedSuggestionProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin({CommandSuggestions.class})
public abstract class MixinChatInputSuggestor {
   @Shadow
   @Final
   EditBox input;
   @Shadow
   boolean keepSuggestions;
   @Shadow
   private ParseResults<SharedSuggestionProvider> currentParse;
   @Shadow
   private CompletableFuture<Suggestions> pendingSuggestions;
   @Shadow
   private SuggestionsList suggestions;

   @Inject(
      method = {"Lnet/minecraft/client/gui/components/CommandSuggestions;updateCommandInfo()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lcom/mojang/brigadier/StringReader;canRead()Z",
         remap = false
      )},
      cancellable = true,
      locals = LocalCapture.CAPTURE_FAILHARD
   )
   public void onRefreshInvoke(CallbackInfo callbackInfo, String input, StringReader reader) {
      String prefix = ".";
      int prefixLength = prefix.length();
      if (reader.canRead(prefixLength) && reader.getString().startsWith(prefix, reader.getCursor())) {
         reader.setCursor(reader.getCursor() + prefixLength);
         if (this.currentParse == null) {
            this.currentParse = CommandManager.getInstance().commandDispatcher.parse(reader, CommandManager.getInstance().commandSource);
         }

         int cursor = this.input.getCursorPosition();
         if (cursor >= 1 && (this.suggestions == null || !this.keepSuggestions)) {
            this.pendingSuggestions = CommandManager.getInstance().commandDispatcher.getCompletionSuggestions(this.currentParse, cursor);
            this.pendingSuggestions.thenRun(this::showSuggestionsWhenReady);
         }

         callbackInfo.cancel();
      }
   }

   @Unique
   private void showSuggestionsWhenReady() {
      if (this.pendingSuggestions.isDone()) {
         this.updateUsageInfo();
      }
   }

   @Shadow
   protected abstract void updateUsageInfo();
}
