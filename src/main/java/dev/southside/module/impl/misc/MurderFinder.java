package dev.southside.module.impl.misc;

import cc.polyfrost.oneconfig.gui.animations.EaseInOutQuad;
import cc.polyfrost.oneconfig.utils.Notifications;
import dev.southside.Southside;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.client.Notification;
import dev.southside.orbit.EventHandler;
import dev.southside.player.FakePlayerEntity;
import dev.southside.utils.combat.TargetFilter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class MurderFinder extends Module {
    private static final Set<Entity> murdererEntities = new HashSet<>();
    private final Set<UUID> detectedUuids = new HashSet<>();
    private final Map<UUID, String> lastHeldItems = new HashMap<>();

    public MurderFinder() {
        super(Category.Misc, "MurderFinder", "Finds players who are murdering you.");
    }

    public static boolean isMurderer(Entity entity) {
        return Southside.INSTANCE.getModuleManager().getModuleByClass(MurderFinder.class).isEnabled()
                && murdererEntities.contains(entity);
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
            String heldItems = itemSignature(mainHand) + "|" + itemSignature(offHand);
            if (!heldItems.equals(lastHeldItems.get(uuid))) {
                detectedUuids.remove(uuid);
                lastHeldItems.put(uuid, heldItems);
            }
            checkMurderItem(living, mainHand);
            checkMurderItem(living, offHand);
        }
    }

    private static String itemSignature(ItemStack stack) {
        return stack.isEmpty() ? "" : stack.getItem().toString() + stack.getComponents();
    }

    private void checkMurderItem(LivingEntity entity, ItemStack stack) {
        if (stack.isEmpty() || detectedUuids.contains(entity.getUUID()) || !(dev.southside.utils.ItemKinds.isSword(stack.getItem()))) {
            return;
        }
        murdererEntities.add(entity);
        detectedUuids.add(entity.getUUID());
        String name = entity instanceof Player player && player.getGameProfile() != null
                ? player.getGameProfile().name() : entity.getDisplayName().getString();
        EaseInOutQuad animation = new EaseInOutQuad(4000, 0.0F, 1.0F, false);
        Notifications.INSTANCE.send("Murder Finder!", name + " is Murder", Notification.iconWarn,
                4000.0F, () -> Notification.getAnimationProgress(animation));
    }

    private void clearState() {
        murdererEntities.clear();
        detectedUuids.clear();
        lastHeldItems.clear();
    }

    @Override
    public void onDisable() {
        clearState();
        super.onDisable();
    }

    @EventHandler
    public void onSetWorld(SetWorldEvent event) {
        clearState();
    }
}
