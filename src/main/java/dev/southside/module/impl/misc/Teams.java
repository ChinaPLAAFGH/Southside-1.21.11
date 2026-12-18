package dev.southside.module.impl.misc;

import dev.southside.Southside;
import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import java.util.Objects;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.PlayerTeam;
import org.jetbrains.annotations.Nullable;

public class Teams extends Module {
   public static Dropdown colorMode = new Dropdown("Mode", "Color", "Color", "Scoreboard");

   public Teams() {
      super(Category.Misc, "Teams", "队伍");
   }

   @Nullable
   public static String getScoreboardTeamName(Entity entity) {
      if (!(entity instanceof Player) || Module.minecraftClient.getConnection() == null) {
         return null;
      }
      PlayerInfo entry = Module.minecraftClient.getConnection().getPlayerInfo(entity.getUUID());
      if (entry == null) {
         return null;
      }
      PlayerTeam team = entry.getTeam();
      return team != null ? team.getName() : null;
   }

   public static boolean isTeammate(Entity entity) {
      if (!(entity instanceof Player) || Module.minecraftClient.player == null) {
         return false;
      }
      if (!Southside.INSTANCE.getModuleManager().getModuleByClass(Teams.class).isEnabled()) {
         return false;
      }
      if (getColorMode() == TeamColorMode.COLOR) {
         return entity.getTeamColor() == Module.minecraftClient.player.getTeamColor();
      }
      return Objects.equals(getScoreboardTeamName(entity), getScoreboardTeamName(Module.minecraftClient.player));
   }

   public static TeamColorMode getColorMode() {
      return colorMode.getCurrentValue().equals("Color") ? TeamColorMode.COLOR : TeamColorMode.SCOREBOARD;
   }

   public enum TeamColorMode {
      SCOREBOARD,
      COLOR
   }
}
