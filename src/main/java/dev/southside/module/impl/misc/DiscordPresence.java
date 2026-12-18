package dev.southside.module.impl.misc;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.Southside;
import dev.southside.orbit.EventHandler;
import dev.southside.event.Stage;
import dev.southside.event.events.SetScreenEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import cc.polyfrost.oneconfig.config.options.impl.Text;
import dev.southside.utils.math.RandomUtils;
import dev.southside.utils.network.CustomPayloadManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import meteordevelopment.discordipc.DiscordIPC;
import meteordevelopment.discordipc.RichPresence;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.EditGameRulesScreen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.realms.RealmsScreen;

public class DiscordPresence extends Module {
   private static final long APPLICATION_ID = 1407245483277287544L;
   private static final int BADGE_UPDATE_INTERVAL = 200;
   private static final RichPresence ACTIVITY = new RichPresence();
   private static final Map<String, String> screenOverrides = new LinkedHashMap<>();

   public final Text line1Text1 = new Text("Line 1 Text 1", "{player}", false, false, "First line message", 100, "{player}");
   public final Text line1Text2 = new Text("Line 1 Text 2", "{server}", false, false, "First line message", 100, "{server}");
   public final Slider line1UpdateDelay = new Slider("Line 1 Update Delay", 200, 50, 1000);
   public final Dropdown line1SelectMode = new Dropdown("Line 1 Select Mode", "Sequential", "Sequential", "Random");
   public final Text line2Text1 = new Text(
      "Line 2 Text 1", "Southside - {client.version}", false, false, "Second line message", 100, "Southside - {client.version}"
   );
   public final Text line2Text2 = new Text("Line 2 Text 2", "{player.mode} Mode", false, false, "Second line message", 100, "{player.mode} Mode");
   public final Text line2Text3 = new Text(
      "Line 2 Text 3", "Playing on {server.difficulty} difficulty.", false, false, "Second line message", 100, "Playing on {server.difficulty} difficulty."
   );
   public final Text line2Text4 = new Text(
      "Line 2 Text 4", "{server.player_count} Players online", false, false, "Second line message", 100, "{server.player_count} Players online"
   );
   public final Slider line2UpdateDelay = new Slider("Line 2 Update Delay", 200, 50, 1000);
   public final Dropdown line2SelectMode = new Dropdown("Line 2 Select Mode", "Sequential", "Sequential", "Random");

   private DiscordBadge currentBadge;
   private int badgeUpdateTicks;
   private boolean forceRefresh;
   private boolean menuPresenceUpdated;
   private final List<String> line1Texts = new ArrayList<>();
   private int line1UpdateTicks;
   private int line1SequentialIndex;
   private final List<String> line2Texts = new ArrayList<>();
   private int line2UpdateTicks;
   private int line2SequentialIndex;

   static {
      putScreenOverride("ru.vidtu.ias.screen.AccountScreen", "Switching account");
      putScreenOverride("com.terraformersmc.modmenu.gui", "Browsing mods");
      putScreenOverride("me.jellysquid.mods.sodium.client", "Changing options");
   }

   public DiscordPresence() {
      super(Category.Misc, "Discord Presence", "南方Discord大王。");
   }

   @Override
   public void onEnable() {
      DiscordIPC.start(APPLICATION_ID, null);
      ACTIVITY.setStart(System.currentTimeMillis() / 1000L);
      ACTIVITY.setLargeImage("southside", "Southside nextgen 1.21.4");
      this.currentBadge = DiscordBadge.LecitronArts;
      this.refreshLine1Texts();
      this.refreshLine2Texts();
      this.badgeUpdateTicks = 0;
      this.line1UpdateTicks = 0;
      this.line2UpdateTicks = 0;
      this.menuPresenceUpdated = false;
      this.line1SequentialIndex = 0;
      this.line2SequentialIndex = 0;
   }

   @Override
   public void onDisable() {
      DiscordIPC.stop();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (event.state != Stage.POST) {
         return;
      }

      boolean activityChanged = this.updateBadge();
      if (CustomPayloadManager.isInGame()) {
         activityChanged |= this.updateLine1();
         activityChanged |= this.updateLine2();
      } else if (!this.menuPresenceUpdated) {
         ACTIVITY.setDetails(minecraftClient.getUser().getName());
         ACTIVITY.setState(describeScreen(minecraftClient.screen));
         activityChanged = true;
      }

      if (activityChanged) {
         DiscordIPC.setActivity(ACTIVITY);
      }
      this.forceRefresh = false;
      this.menuPresenceUpdated = !CustomPayloadManager.isInGame();
   }

   private boolean updateBadge() {
      if (this.badgeUpdateTicks < BADGE_UPDATE_INTERVAL && !this.forceRefresh) {
         this.badgeUpdateTicks++;
         return false;
      }

      this.currentBadge.applyToPresence();
      this.badgeUpdateTicks = 0;
      return true;
   }

   private boolean updateLine1() {
      if (this.line1UpdateTicks < this.line1UpdateDelay.getValue().intValue() && !this.forceRefresh) {
         this.line1UpdateTicks++;
         return false;
      }

      if (!this.line1Texts.isEmpty()) {
         int index;
         if (this.line1SelectMode.isMode("Sequential")) {
            if (this.line1SequentialIndex >= this.line1Texts.size()) {
               this.line1SequentialIndex = 0;
            }
            index = this.line1SequentialIndex++;
         } else {
            index = RandomUtils.random.nextInt(this.line1Texts.size());
         }
         ACTIVITY.setDetails(this.formatPlaceholders(this.line1Texts.get(index)));
      }

      this.line1UpdateTicks = 0;
      return true;
   }

   private boolean updateLine2() {
      if (this.line2UpdateTicks < this.line2UpdateDelay.getValue().intValue() && !this.forceRefresh) {
         this.line2UpdateTicks++;
         return false;
      }

      if (!this.line2Texts.isEmpty()) {
         int index;
         if (this.line2SelectMode.isMode("Sequential")) {
            if (this.line2SequentialIndex >= this.line2Texts.size()) {
               this.line2SequentialIndex = 0;
            }
            index = this.line2SequentialIndex++;
         } else {
            index = RandomUtils.random.nextInt(this.line2Texts.size());
         }
         ACTIVITY.setState(this.formatPlaceholders(this.line2Texts.get(index)));
      }

      this.line2UpdateTicks = 0;
      return true;
   }

   public void refreshLine1Texts() {
      this.refreshTexts(this.line1Texts, this.line1Text1, this.line1Text2);
   }

   public void refreshLine2Texts() {
      this.refreshTexts(this.line2Texts, this.line2Text1, this.line2Text2, this.line2Text3, this.line2Text4);
   }

   private void refreshTexts(List<String> target, Text... settings) {
      target.clear();
      for (Text setting : settings) {
         String value = setting.getValue();
         target.add(value != null && !value.isEmpty() ? value : setting.getDefaultValue());
      }
      this.forceRefresh = true;
   }

   public String formatPlaceholders(String template) {
      if (template == null || template.isEmpty()) {
         return "Southside";
      }

      String text = template;
      if (Southside.INSTANCE != null) {
         text = text.replace("{client.version}", Southside.VERSION);
      }
      if (minecraftClient.getUser() != null) {
         text = text.replace("{player}", minecraftClient.getUser().getName());
      }
      if (minecraftClient.player != null) {
         String mode = minecraftClient.player.isCreative() ? "Creative"
            : minecraftClient.player.isSpectator() ? "Spectator" : "Survival";
         text = text.replace("{player.mode}", mode);
      }

      if (minecraftClient.getCurrentServer() != null) {
         text = text.replace("{server}", minecraftClient.getCurrentServer().name);
      } else if (minecraftClient.isLocalServer()) {
         text = text.replace("{server}", "Singleplayer");
      } else {
         text = text.replace("{server}", "Main Menu");
      }

      if (minecraftClient.getConnection() != null && minecraftClient.getConnection().getOnlinePlayers() != null) {
         text = text.replace("{server.player_count}", String.valueOf(minecraftClient.getConnection().getOnlinePlayers().size()));
      } else {
         text = text.replace("{server.player_count}", "0");
      }
      if (minecraftClient.level != null) {
         text = text.replace("{server.difficulty}", minecraftClient.level.getDifficulty().getKey());
      } else {
         text = text.replace("{server.difficulty}", "Unknown");
      }
      return text.isEmpty() ? "Southside User" : text;
   }

   @EventHandler
   public void onSetScreen(SetScreenEvent event) {
      if (!CustomPayloadManager.isInGame()) {
         this.menuPresenceUpdated = false;
      }
   }

   private static String describeScreen(Screen screen) {
      if (screen instanceof TitleScreen) {
         return "Looking at title screen";
      } else if (screen instanceof SelectWorldScreen) {
         return "Selecting world";
      } else if (screen instanceof CreateWorldScreen || screen instanceof EditGameRulesScreen) {
         return "Creating world";
      } else if (screen instanceof EditWorldScreen) {
         return "Editing world";
      } else if (screen instanceof LevelLoadingScreen) {
         return "Loading world";
      } else if (screen instanceof JoinMultiplayerScreen) {
         return "Selecting server";
      } else if (screen instanceof ManageServerScreen) {
         return "Adding server";
      } else if (screen instanceof ConnectScreen || screen instanceof DirectJoinServerScreen) {
         return "Connecting to server";
      } else if (screen instanceof OptionsScreen || screen instanceof SkinCustomizationScreen || screen instanceof SoundOptionsScreen
         || screen instanceof VideoSettingsScreen || screen instanceof ControlsScreen || screen instanceof LanguageSelectScreen
         || screen instanceof ChatOptionsScreen || screen instanceof PackSelectionScreen || screen instanceof AccessibilityOptionsScreen) {
         return "Changing options";
      } else if (screen instanceof WinScreen) {
         return "Reading credits";
      } else if (screen instanceof RealmsScreen) {
         return "Browsing Realms";
      }

      if (screen != null) {
         String className = screen.getClass().getName();
         for (Map.Entry<String, String> override : screenOverrides.entrySet()) {
            if (className.startsWith(override.getKey())) {
               return override.getValue();
            }
         }
      }
      return "In main menu";
   }

   public static void putScreenOverride(String classPrefix, String description) {
      screenOverrides.put(classPrefix, description);
   }

   public static void removeScreenOverride(String classPrefix) {
      screenOverrides.remove(classPrefix);
   }

   public enum DiscordBadge {
      yige("yige", "yige"),
      LecitronArts("lecitronarts", "LecitronArts");

      private final String smallImageKey;
      private final String smallImageText;

      DiscordBadge(String imageKey, String imageText) {
         this.smallImageKey = imageKey;
         this.smallImageText = imageText;
      }

      public void applyToPresence() {
         ACTIVITY.setSmallImage(this.smallImageKey, this.smallImageText);
      }
   }
}
