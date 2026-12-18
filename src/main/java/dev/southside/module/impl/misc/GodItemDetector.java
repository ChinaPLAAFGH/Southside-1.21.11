package dev.southside.module.impl.misc;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.gui.animations.EaseInOutQuad;
import cc.polyfrost.oneconfig.renderer.asset.Icon;
import cc.polyfrost.oneconfig.utils.Notifications;
import dev.southside.Southside;
import dev.southside.event.PacketDirection;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.event.events.TickEvent;
import cc.polyfrost.oneconfig.utils.gui.OneUIScreen;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.client.Notification;
import dev.southside.orbit.EventHandler;
import dev.southside.player.FakePlayerEntity;
import dev.southside.utils.combat.TargetFilter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class GodItemDetector extends Module {
    public static final Set<Entity> godAxeEntities = new HashSet<>();
    public static final Set<Entity> maceEntities = new HashSet<>();
    public static final Set<Entity> endCrystalEntities = new HashSet<>();
    public static final Set<Entity> godAppleEntities = new HashSet<>();
    public static final Set<Entity> knockbackBallEntities = new HashSet<>();

    public final Dropdown godItemTags = new Dropdown("God Item Tags",
            new String[]{"Disabled", "NameTag", "Detector", "Both"},
            "Select which module renders God item tags", 4, 1);

    private final Set<UUID> detectedUuids = new HashSet<>();
    private final Map<UUID, HeldItems> lastHeldItems = new HashMap<>();

    public GodItemDetector() {
        super(Category.Misc, "GodItemDetector", "防止被黑客偷袭，，，");
    }

    public static GodItemDetector getInstance() {
        if (Southside.INSTANCE == null || Southside.INSTANCE.getModuleManager() == null) {
            return null;
        }
        try {
            return Southside.INSTANCE.getModuleManager().getModuleByClass(GodItemDetector.class);
        } catch (NoSuchElementException ignored) {
            return null;
        }
    }

    public static boolean hasKnockbackBall(Entity entity) {
        GodItemDetector detector = getInstance();
        return detector != null && detector.isEnabled() && knockbackBallEntities.contains(entity);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.level == null || mc.player == null) {
            return;
        }
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || living == mc.player
                    || entity instanceof FakePlayerEntity || !TargetFilter.isTargetTypeEnabled(entity)) {
                continue;
            }
            UUID uuid = living.getUUID();
            ItemStack mainHand = living.getMainHandItem();
            ItemStack offHand = living.getOffhandItem();
            HeldItems heldItems = lastHeldItems.get(uuid);
            if (heldItems == null || !ItemStack.isSameItemSameComponents(mainHand, heldItems.mainHand())
                    || !ItemStack.isSameItemSameComponents(offHand, heldItems.offHand())) {
                detectedUuids.remove(uuid);
                lastHeldItems.put(uuid, new HeldItems(mainHand.copy(), offHand.copy()));
            }
            checkGodItem(living, mainHand, false);
            checkGodItem(living, offHand, true);
        }
    }

    // Snapshots retain the original item/component comparison while ignoring stack count.
    private record HeldItems(ItemStack mainHand, ItemStack offHand) {}

    private static String displayName(Entity entity) {
        return entity instanceof Player player && player.getGameProfile() != null
                ? player.getGameProfile().name() : entity.getDisplayName().getString();
    }

    private void checkGodItem(LivingEntity entity, ItemStack stack, boolean offhand) {
        if (stack.isEmpty() || detectedUuids.contains(entity.getUUID())) {
            return;
        }
        Set<Entity> holders;
        String title;
        if (stack.is(Items.GOLDEN_AXE) && stack.getComponents().toString().contains("一刀999!")) {
            holders = godAxeEntities;
            title = "GodAxe Detected!";
        } else if (stack.is(Items.MACE)) {
            holders = maceEntities;
            title = "Mace Detected!";
        } else if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
            holders = godAppleEntities;
            title = "AppleCare+ Detected!";
        } else if (stack.is(Items.END_CRYSTAL)) {
            holders = endCrystalEntities;
            title = "EndCrystal Detected!";
        } else if (stack.is(Items.SLIME_BALL) && !stack.has(DataComponents.CUSTOM_NAME)) {
            holders = knockbackBallEntities;
            title = "KBBall Detected!";
        } else {
            return;
        }
        holders.add(entity);
        detectedUuids.add(entity.getUUID());
        showNotification(title, displayName(entity) + " has " + stack.getHoverName().getString()
                + (offhand ? " on offhand" : ""), Notification.iconWarn);
    }

    private static void showNotification(String title, String message, Icon icon) {
        if (mc.level == null && !(mc.screen instanceof OneUIScreen)) {
            return;
        }
        EaseInOutQuad animation = new EaseInOutQuad(4000, 0.0F, 1.0F, false);
        Notifications.INSTANCE.send(title, message, icon, 4000.0F, () -> Notification.getAnimationProgress(animation));
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.getDirection() != PacketDirection.RECEIVE || mc.level == null
                || !(event.getPacket() instanceof ClientboundAnimatePacket animation)
                || animation.getAction() != 0) {
            return;
        }
        Entity entity = mc.level.getEntity(animation.getId());
        if (entity == null || !godAxeEntities.remove(entity)) {
            return;
        }
        detectedUuids.remove(entity.getUUID());
        lastHeldItems.remove(entity.getUUID());
        showNotification("GodAxe Consumed!", displayName(entity) + "'s GodAxe has been used up!", Notification.iconInfo);
    }

    private void clearState() {
        godAxeEntities.clear();
        maceEntities.clear();
        endCrystalEntities.clear();
        godAppleEntities.clear();
        knockbackBallEntities.clear();
        detectedUuids.clear();
        lastHeldItems.clear();
    }

    @EventHandler
    public void onSetWorld(SetWorldEvent event) {
        clearState();
    }

    @Override
    public void onDisable() {
        clearState();
        super.onDisable();
    }

    public enum DetectionSource {
        NAMETAG, DETECTOR
    }

    public enum GodItemTagMode {
        DISABLED, NAMETAG, DETECTOR, BOTH
    }
}
