package dev.southside.player;

import cc.polyfrost.oneconfig.gui.animations.EaseInOutQuad;
import cc.polyfrost.oneconfig.utils.Notifications;
import cc.polyfrost.oneconfig.utils.gui.OneUIScreen;
import dev.southside.module.Module;
import dev.southside.module.impl.client.Notification;
import dev.southside.module.impl.client.Notification.NotificationType;
import java.util.ArrayList;

public class FriendManager {
   public final ArrayList<String> friends = new ArrayList<>();

   public void removeFriend(String name) {
      if (this.friends.contains(name)) {
         this.friends.remove(name);
         this.notifyChange("Removed friend: " + name, NotificationType.ENABLED);
      } else {
         this.notifyChange("Friend not found: " + name, NotificationType.ENABLED);
      }
   }

   public void addFriend(String name) {
      if (!this.friends.contains(name)) {
         this.friends.add(name);
         this.notifyChange("Added friend: " + name, NotificationType.ENABLED);
      } else {
         this.notifyChange(name + " is already your friend!", NotificationType.WARN);
      }
   }

   private void notifyChange(String message, NotificationType type) {
      if (!this.canShowNotification()) {
         return;
      }
      double durationSeconds = Notification.notification.keepTime.getValue().doubleValue();
      if (!this.canShowNotification()) {
         return;
      }
      EaseInOutQuad progress = new EaseInOutQuad((int)(durationSeconds * 1000.0), 0.0F, 1.0F, false);
      Notifications.INSTANCE.send("Friend Manager", message, switch (type) {
         case INFO -> Notification.iconInfo;
         case WARN -> Notification.iconWarn;
         case ERROR -> Notification.iconError;
         case ENABLED -> Notification.iconEnabled;
         case DISABLED -> Notification.iconDisabled;
      }, (float)(durationSeconds * 1000.0), () -> Notification.getAnimationProgress(progress));
   }

   private boolean canShowNotification() {
      return Module.minecraftClient.level != null || Module.minecraftClient.screen instanceof OneUIScreen;
   }
}
