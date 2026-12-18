package dev.southside.module.impl.misc;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.gui.animations.EaseInOutQuad;
import cc.polyfrost.oneconfig.renderer.asset.Icon;
import cc.polyfrost.oneconfig.utils.Notifications;
import dev.southside.event.PacketDirection;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.PlayerTickEvent;
import cc.polyfrost.oneconfig.utils.gui.OneUIScreen;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.client.Notification;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.TimerUtil;
import java.awt.EventQueue;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.imageio.ImageIO;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public class AutoPlay extends Module {
    public final Switch autoScreenShot = new Switch("AutoScreenShot", true);
    public final Switch screenCopy = new Switch("ScreenCopy", false);
    public final Switch autoJoin = new Switch("AutoJoin", true);
    public final Switch auto3rdPerson = new Switch("Auto3rdPerson", true);
    public final Slider nextGameDelay = new Slider("NextGameDelay", 5, 0, 20, 1);

    private final TimerUtil joinTimer = new TimerUtil();
    private final TimerUtil screenshotTimer = new TimerUtil();
    private boolean autoJoinPending;
    private boolean pendingScreenshot;

    public AutoPlay() {
        super(Category.Misc, "AutoPlay");
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.getDirection() != PacketDirection.RECEIVE || mc.level == null
                || !(event.getPacket() instanceof ClientboundSetTitleTextPacket title)) {
            return;
        }
        ClientLevel world = mc.level;
        String message = title.text().getString();
        mc.execute(() -> {
            if (isEnabled() && mc.level == world) {
                handleTitle(message);
            }
        });
    }

    private void handleTitle(String title) {
        boolean victory = title.contains("胜利");
        if (victory && autoScreenShot.getValue()) {
            if (auto3rdPerson.getValue()) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            }
            pendingScreenshot = true;
            screenshotTimer.reset();
        }
        if (autoJoin.getValue() && (victory || title.contains("观察者"))) {
            showNotification("Will join next game after " + nextGameDelay.getValue() + "s",
                    Notification.iconWarn, nextGameDelay.getValue().doubleValue());
            autoJoinPending = true;
            joinTimer.reset();
        }
    }

    @EventHandler
    public void onPlayerTick(PlayerTickEvent event) {
        if (mc.player == null) {
            return;
        }
        if (pendingScreenshot && screenshotTimer.hasPassed(500L)) {
            mc.execute(this::takeScreenshot);
            pendingScreenshot = false;
        }
        if (autoJoin.getValue() && autoJoinPending
                && joinTimer.hasPassed(nextGameDelay.getValue().longValue() * 1000L)) {
            useNextGameItem();
            autoJoinPending = false;
            joinTimer.reset();
        }
    }

    private void useNextGameItem() {
        if (mc.gameMode == null) {
            return;
        }
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (stack.isEmpty() || !stack.getHoverName().getString().contains("再来一局")) {
                continue;
            }
            int previousSlot = mc.player.getInventory().getSelectedSlot();
            mc.player.getInventory().setSelectedSlot(slot);
            try {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            } finally {
                mc.player.getInventory().setSelectedSlot(previousSlot);
            }
            showNotification("Used item to join next game", Notification.iconWarn);
            return;
        }
    }

    private void takeScreenshot() {
        String fileName = "[AutoScreenshot]" + new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss").format(new Date()) + ".jpg";
        try {
            Screenshot.grab(mc.gameDirectory, fileName, mc.getMainRenderTarget(), 1,
                    message -> onScreenshotSaved(fileName, message));
        } finally {
            if (auto3rdPerson.getValue()) {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            }
        }
    }

    private void onScreenshotSaved(String fileName, Component message) {
        mc.execute(() -> {
            mc.gui.getChat().addMessage(message);
            if (screenCopy.getValue()) {
                File screenshot = new File(mc.gameDirectory, "screenshots/" + fileName);
                EventQueue.invokeLater(() -> copyScreenshotToClipboard(screenshot));
            }
        });
    }

    private static void copyScreenshotToClipboard(File file) {
        try {
            BufferedImage image = ImageIO.read(file);
            if (image != null) {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new ImageTransferable(image), null);
                mc.execute(() -> showNotification("Screenshot copied to clipboard", Notification.iconInfo));
            }
        } catch (Exception exception) {
            mc.execute(() -> showNotification("Failed to copy screenshot", Notification.iconWarn));
        }
    }

    private static void showNotification(String message, Icon icon) {
        showNotification(message, icon, Notification.notification.keepTime.getValue().doubleValue());
    }

    private static void showNotification(String message, Icon icon, double durationSeconds) {
        if (mc.level == null && !(mc.screen instanceof OneUIScreen)) {
            return;
        }
        double durationMillis = durationSeconds * 1000.0;
        EaseInOutQuad animation = new EaseInOutQuad((int) durationMillis, 0.0F, 1.0F, false);
        Notifications.INSTANCE.send("AutoPlay", message, icon, (float) durationMillis,
                () -> Notification.getAnimationProgress(animation));
    }

    private record ImageTransferable(BufferedImage image) implements Transferable {
        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor);
        }

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.imageFlavor};
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return image;
        }
    }
}
