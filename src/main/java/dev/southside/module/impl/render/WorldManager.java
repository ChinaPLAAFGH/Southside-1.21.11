package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.world.WorldTimeOverride;
import java.util.StringJoiner;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;

public class WorldManager extends Module {
   public final Switch time = new Switch("Time", false);
   public final Dropdown timeMode = new Dropdown("Time Mode", "Pinned", "Pinned", "Fast");
   public final Slider timeValue = new Slider("Time Value", 1, 0, 24, 1);
   public final Slider timeSpeed = new Slider("Time Speed", 2.0, 0.5, 20.0, 0.5);
   public final Switch weather = new Switch("Weather", false);
   public final Dropdown weatherMode = new Dropdown("Weather Mode", "Clear", "Clear", "Rain", "Thunder", "Snow");
   public static boolean forceSnow;
   public static boolean forceRain;

   private final WorldTimeOverride timeOverride = new WorldTimeOverride();
   private ClientLevel weatherWorld;
   private float serverRainGradient;
   private float serverThunderGradient;
   private boolean serverRaining;
   private boolean weatherOverridden;

   public WorldManager() {
      super(Category.Render, "WorldManager");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      hideIf(timeMode.getLabel(), () -> !time.getValue());
      hideIf(timeValue.getLabel(), () -> !time.getValue() || !timeMode.isMode("Pinned"));
      hideIf(timeSpeed.getLabel(), () -> !time.getValue() || !timeMode.isMode("Fast"));
      hideIf(weatherMode.getLabel(), () -> !weather.getValue());
   }

   @Override
   public String getInfoText() {
      StringJoiner info = new StringJoiner(" ");
      if (time.getValue()) {
         info.add("Time:" + timeMode.getCurrentValue());
      }
      if (weather.getValue()) {
         info.add("Weather:" + weatherMode.getCurrentValue());
      }
      return info.toString();
   }

   @Override
   public void onEnable() {
      timeOverride.capture(mc.level);
      captureWeather(mc.level);
   }

   @Override
   public void onDisable() {
      timeOverride.restore(mc.level);
      restoreWeather();
      weatherWorld = null;
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (event.isSend()) {
         return;
      }
      ClientLevel world = mc.level;
      if (time.getValue() && event.getPacket() instanceof ClientboundSetTimePacket packet) {
         event.setCancelled(true);
         mc.execute(() -> {
            if (mc.level == world) {
               timeOverride.acceptServerTime(world, packet);
               if (!isEnabled() || !time.getValue()) {
                  timeOverride.restore(world);
               }
            }
         });
      } else if (weather.getValue() && event.getPacket() instanceof ClientboundGameEventPacket packet
         && isWeatherUpdate(packet)) {
         event.setCancelled(true);
         mc.execute(() -> {
            if (world != null && mc.level == world) {
               if (weatherWorld != world) {
                  captureWeather(world);
               }
               if (packet.getEvent() == ClientboundGameEventPacket.START_RAINING) {
                  serverRaining = true;
               } else if (packet.getEvent() == ClientboundGameEventPacket.STOP_RAINING) {
                  serverRaining = false;
               } else if (packet.getEvent() == ClientboundGameEventPacket.RAIN_LEVEL_CHANGE) {
                  serverRainGradient = packet.getParam();
               } else if (packet.getEvent() == ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE) {
                  serverThunderGradient = packet.getParam();
               }
               if (!weatherOverridden || !isEnabled() || !weather.getValue()) {
                  applyServerWeather(world);
               }
               if (!isEnabled()) {
                  weatherWorld = null;
               }
            }
         });
      }
   }

   private boolean isWeatherUpdate(ClientboundGameEventPacket packet) {
      return packet.getEvent() == ClientboundGameEventPacket.START_RAINING
         || packet.getEvent() == ClientboundGameEventPacket.STOP_RAINING
         || packet.getEvent() == ClientboundGameEventPacket.RAIN_LEVEL_CHANGE
         || packet.getEvent() == ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE;
   }

   @EventHandler
   public void onTick(TickEvent event) {
      ClientLevel world = mc.level;
      if (weatherWorld != world) {
         captureWeather(world);
      }
      if (world == null) {
         timeOverride.capture(null);
         return;
      }
      if (!time.getValue()) {
         timeOverride.restore(world);
      } else if (timeMode.isMode("Pinned")) {
         timeOverride.applyPinned(world, timeValue.getValue().longValue() * 1000L);
      } else {
         timeOverride.applyFast(world, timeSpeed.getValue().doubleValue());
      }
      if (weather.getValue()) {
         applyWeather(world);
      } else {
         restoreWeather();
      }
   }

   private void applyWeather(ClientLevel world) {
      if (!weatherOverridden) {
         captureWeather(world);
      }
      weatherOverridden = true;
      forceSnow = weatherMode.isMode("Snow");
      forceRain = weatherMode.isMode("Rain") || weatherMode.isMode("Thunder");
      boolean raining = !weatherMode.isMode("Clear");
      world.getLevelData().setRaining(raining);
      world.setRainLevel(raining ? 1.0F : 0.0F);
      world.setThunderLevel(weatherMode.isMode("Thunder") ? 1.0F : 0.0F);
   }

   private void captureWeather(ClientLevel world) {
      weatherWorld = world;
      weatherOverridden = false;
      forceSnow = false;
      forceRain = false;
      if (world != null) {
         serverRainGradient = world.getRainLevel(1.0F);
         serverThunderGradient = world.getThunderLevel(1.0F);
         serverRaining = world.getLevelData().isRaining();
      }
   }

   private void restoreWeather() {
      forceSnow = false;
      forceRain = false;
      if (weatherOverridden && weatherWorld != null && weatherWorld == mc.level) {
         applyServerWeather(weatherWorld);
      }
      weatherOverridden = false;
   }

   private void applyServerWeather(ClientLevel world) {
      world.getLevelData().setRaining(serverRaining);
      world.setRainLevel(serverRainGradient);
      world.setThunderLevel(serverThunderGradient);
   }
}
