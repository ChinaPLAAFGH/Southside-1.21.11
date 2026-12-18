package dev.southside.module.impl.world;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.gui.animations.EaseInOutQuad;
import cc.polyfrost.oneconfig.utils.Notifications;
import dev.southside.orbit.EventHandler;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import dev.southside.event.events.PacketEvent;
import cc.polyfrost.oneconfig.utils.gui.OneUIScreen;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.client.Notification;

public class LightningTracker extends Module {
   private static final int NOTIFICATION_DURATION_MS = 10000;
   public final Switch useAddEntity = new Switch("Use AddEntity", false);
   public final Switch useSound = new Switch("Use Sound", false);

   public LightningTracker() {
      super(Category.World, "LightningTracker");
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (this.useAddEntity.getValue() && event.getPacket() instanceof ClientboundAddEntityPacket spawn
         && spawn.getType() == EntityType.LIGHTNING_BOLT) {
         this.reportStrike(spawn.getX(), spawn.getY(), spawn.getZ());
      }
      if (this.useSound.getValue() && event.getPacket() instanceof ClientboundSoundPacket sound
         && (sound.getSound().equals(SoundEvents.LIGHTNING_BOLT_THUNDER)
            || sound.getSound().equals(SoundEvents.LIGHTNING_BOLT_IMPACT))) {
         this.reportStrike(sound.getX(), sound.getY(), sound.getZ());
      }
   }

   private void reportStrike(double x, double y, double z) {
      String message = String.format("[Lightning Tracker] X=%.1f, Y=%.1f, Z=%.1f", x, y, z);
      this.sendChatCaution(message);
      if (minecraftClient.level != null || minecraftClient.screen instanceof OneUIScreen) {
         EaseInOutQuad animation = new EaseInOutQuad(NOTIFICATION_DURATION_MS, 0.0F, 1.0F, false);
         Notifications.INSTANCE.send(
            "LightningTracker", message, Notification.iconWarn, (float)NOTIFICATION_DURATION_MS,
            () -> Notification.getAnimationProgress(animation)
         );
      }
   }
}
