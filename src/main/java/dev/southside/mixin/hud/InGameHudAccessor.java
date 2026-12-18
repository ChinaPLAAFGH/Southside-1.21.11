package dev.southside.mixin.hud;

import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.world.scores.PlayerScoreEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({Gui.class})
public interface InGameHudAccessor {
   @Invoker("getFont")
   Font invokeGetTextRenderer();

   @Accessor("minecraft")
   Minecraft getClient();

   @Accessor("SCORE_DISPLAY_ORDER")
   static Comparator<PlayerScoreEntry> getSCOREBOARD_ENTRY_COMPARATOR() {
      return null;
   }
}
