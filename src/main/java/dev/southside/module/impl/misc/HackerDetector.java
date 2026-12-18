package dev.southside.module.impl.misc;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.Southside;
import dev.southside.module.impl.misc.hackerdetector.check.impl.BlinkCheck;
import dev.southside.module.impl.misc.hackerdetector.check.Check;
import dev.southside.module.impl.misc.hackerdetector.check.impl.FastWebCheck;
import dev.southside.module.impl.misc.hackerdetector.player.PlayerData;
import dev.southside.module.impl.misc.hackerdetector.check.PacketCheck;
import dev.southside.module.impl.misc.hackerdetector.check.NormalCheck;
import dev.southside.module.impl.misc.hackerdetector.check.impl.ScaffoldPlacementCheck;
import dev.southside.module.impl.misc.hackerdetector.check.impl.ScaffoldRotationCheck;
import dev.southside.module.impl.misc.hackerdetector.check.impl.ScaffoldTowerCheck;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.PlayerTickEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.ChatUtils;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public class HackerDetector extends Module {
    public final Switch log = new Switch("Log", false);
    public final Switch notification = new Switch("Notification", true);
    public final Switch persist = new Switch("Persist", false);
    public final Slider flagVL = new Slider("Flag VL", 10.0, 1.0, 100.0);
    public final Switch fastWebCheck = new Switch("FastWeb Check", true);
    public final Switch blinkCheck = new Switch("Blink Check", true);
    public final Switch scaffoldCheck = new Switch("Scaffold Check", true);
    public final Switch testSelf = new Switch("Test (Self)", false);
    public final Slider violationDecay = new Slider("VL Decay/s", 0.5, 0.0, 5.0, 0.1);

    private final Map<UUID, PlayerData> profiles = new ConcurrentHashMap<>();
    private volatile List<Check> checks = List.of();
    private Map<UUID, Float> savedViolationLevels = Map.of();

    public HackerDetector() {
        super(Category.Misc, "HackerDetector", "Detects hackers");
    }

    @Override
    public void onEnable() {
        checks = List.of(new FastWebCheck(), new BlinkCheck(), new ScaffoldPlacementCheck(),
                new ScaffoldRotationCheck(), new ScaffoldTowerCheck());
        savedViolationLevels = persist.getValue() ? loadProfiles() : Map.of();
        super.onEnable();
    }

    public PlayerData getProfileByUuid(UUID uuid) {
        return profiles.get(uuid);
    }

    public boolean isFlaggedHacker(Entity entity) {
        PlayerData profile = entity == null ? null : profiles.get(entity.getUUID());
        return profile != null && profile.getViolationLevel() > flagVL.getValue().intValue();
    }

    private boolean isCheckEnabled(Check check) {
        if (check instanceof FastWebCheck) {
            return fastWebCheck.getValue();
        }
        if (check instanceof BlinkCheck) {
            return blinkCheck.getValue();
        }
        return (check instanceof ScaffoldPlacementCheck || check instanceof ScaffoldRotationCheck
                || check instanceof ScaffoldTowerCheck) && scaffoldCheck.getValue();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        for (Check check : checks) {
            if (check instanceof PacketCheck packetCheck && isCheckEnabled(check)) {
                packetCheck.handlePacket();
            }
        }
    }

    @EventHandler
    public void onPlayerTick(PlayerTickEvent event) {
        if (mc.player == null || mc.level == null || mc.player.tickCount <= 10) {
            return;
        }
        float decay = violationDecay.getValue().floatValue() / 20.0F;
        float threshold = flagVL.getValue().intValue();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof Player player) || testSelf.getValue() != (player == mc.player)) {
                continue;
            }
            PlayerData profile = profiles.computeIfAbsent(player.getUUID(), uuid -> {
                PlayerData created = new PlayerData(player);
                if (persist.getValue()) {
                    created.setViolationLevel(savedViolationLevels.getOrDefault(uuid, 0.0F));
                }
                return created;
            });
            if (decay > 0.0F && profile.getViolationLevel() > 0.0F) {
                profile.setViolationLevel(Math.max(0.0F, profile.getViolationLevel() - decay));
            }
            for (Check check : checks) {
                if (check instanceof NormalCheck playerCheck && isCheckEnabled(check)) {
                    playerCheck.onUpdate(profile);
                }
            }
            if (profile.getViolationLevel() > threshold && profile.isFlagAnnouncementReady()) {
                ChatUtils.sendError(Component.literal(player.getName().getString() + " flagged as hacker (VL: "
                        + String.format("%.1f", profile.getViolationLevel()) + ")"));
                profile.setFlagAnnouncementReady(false);
            }
            if (profile.getViolationLevel() <= threshold * 0.5F) {
                profile.setFlagAnnouncementReady(true);
            }
        }
    }

    private static Path profileFile() {
        return Southside.DIRECTORY.toPath().resolve("hackers.dat");
    }

    private static Map<UUID, Float> loadProfiles() {
        try (ObjectInputStream input = new ObjectInputStream(Files.newInputStream(profileFile()))) {
            if (!(input.readObject() instanceof Map<?, ?> stored)) {
                return Map.of();
            }
            Map<UUID, Float> result = new HashMap<>();
            for (Map.Entry<?, ?> entry : stored.entrySet()) {
                if (entry.getKey() instanceof UUID uuid && entry.getValue() instanceof Float level) {
                    result.put(uuid, level);
                }
            }
            return result;
        } catch (ClassNotFoundException | IOException ignored) {
            return Map.of();
        }
    }

    private void saveProfiles() {
        if (!persist.getValue() || profiles.isEmpty()) {
            return;
        }
        Map<UUID, Float> snapshot = new HashMap<>();
        profiles.forEach((uuid, profile) -> snapshot.put(uuid, profile.getViolationLevel()));
        savedViolationLevels = snapshot;
        try (ObjectOutputStream output = new ObjectOutputStream(Files.newOutputStream(profileFile()))) {
            output.writeObject(snapshot);
        } catch (IOException exception) {
            Southside.LOGGER.warn("Failed to save hackers.dat", exception);
        }
    }

    @EventHandler
    public void onSetWorld(SetWorldEvent event) {
        if (mc.level != null) {
            saveProfiles();
            profiles.clear();
        }
    }

    @Override
    public void onDisable() {
        saveProfiles();
        checks = List.of();
        profiles.clear();
        super.onDisable();
    }
}
