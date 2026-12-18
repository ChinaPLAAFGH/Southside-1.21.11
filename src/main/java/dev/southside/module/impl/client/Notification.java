package dev.southside.module.impl.client;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.EaseInOutQuad;
import cc.polyfrost.oneconfig.internal.assets.SVGs;
import cc.polyfrost.oneconfig.renderer.asset.Icon;
import cc.polyfrost.oneconfig.utils.Notifications;
import cc.polyfrost.oneconfig.utils.gui.OneUIScreen;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import dev.southside.module.Category;
import dev.southside.module.Module;

public class Notification extends Module {
   public static Notification notification;
   public static final Icon iconEnabled = new Icon(SVGs.NOTIFICATION_ENABLED);
   public static final Icon iconDisabled = new Icon(SVGs.NOTIFICATION_DISABLED);
   public static final Icon iconInfo = new Icon(SVGs.INFO_ARROW);
   public static final Icon iconWarn = new Icon(SVGs.WARNING);
   public static final Icon iconError = new Icon(SVGs.ERROR);
   public final Slider keepTime = new Slider("Keep Time", 1, 0, 5, 0.1);

   public Notification() {
      super(Category.Client, "Notification");
      notification = this;
   }

   @Override
   public void onEnable() {
      setEnabled(false);
   }

   public static float getAnimationProgress(Animation animation) {
      return animation.get(GuiUtils.getDeltaTime());
   }

   public static void show(String title, String message, NotificationType type) {
      mc.execute(() -> {
         if (mc.level == null && !(mc.screen instanceof OneUIScreen)) {
            return;
         }
         float duration = notification == null ? 1000.0F : notification.keepTime.getValue().floatValue() * 1000.0F;
         EaseInOutQuad progress = new EaseInOutQuad((int) duration, 0.0F, 1.0F, false);
         Icon icon = switch (type) {
            case INFO -> iconInfo;
            case WARN -> iconWarn;
            case ERROR -> iconError;
            case ENABLED -> iconEnabled;
            case DISABLED -> iconDisabled;
         };
         Notifications.INSTANCE.send(title, message, icon, duration, () -> getAnimationProgress(progress));
      });
   }

   public enum NotificationType {
      INFO, WARN, ERROR, ENABLED, DISABLED
   }
}
