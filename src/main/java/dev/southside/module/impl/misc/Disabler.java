package dev.southside.module.impl.misc;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import com.google.gson.JsonObject;
import dev.southside.Southside;
import dev.southside.event.PacketDirection;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.manager.ServerPacketManager;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.ModuleManager;
import dev.southside.module.impl.movement.GrimFly;
import dev.southside.module.impl.player.InvManager;
import dev.southside.module.impl.player.NoFall;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.ChatUtils;
import dev.southside.utils.math.DeltaThreshold;
import dev.southside.utils.math.RandomUtils;
import dev.southside.utils.network.PacketUtils;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundContainerSlotStateChangedPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.phys.Vec3;

public class Disabler extends Module {
    public final Switch badPacketsA = option("Grim", "Bad Packets A", "Filter duplicate selected-slot packets", true);
    public final Switch badPacketsB = option("Grim", "Bad Packets B", "Filter interactions with your own entity", false);
    public final Switch badPacketsD = option("Grim", "Bad Packets D", "Filter pitch outside the valid range", false);
    public final Switch badPacketsF = option("Grim", "Bad Packets F", "Filter repeated sprint-state commands", false);
    public final Switch badPacketsP = option("Grim", "Bad Packets P", "Filter invalid inventory click buttons", false);
    public final Switch badPacketsW = option("Grim", "Bad Packets W", "Filter interactions with missing entities", false);
    public final Switch badPacketsX = option("Grim", "Bad Packets X", "Filter additional sprint commands", false);
    public final Switch badPacketsY = option("Grim", "Bad Packets Y", "Filter invalid slot-state updates", false);
    public final Switch inventory = option("Grim", "Inventory Sprint", "Suspend sprinting around inventory actions", false);
    public final Switch aimDuplicateLook = option("Grim", "Duplicate Look", "Adjust duplicate look packets", false);
    public static final Switch grimPost = option("Grim", "Grim Post", "Delay incoming packets until the movement update", false);
    public final Switch showLogging = option("Grim", "Show Logging", "Show adjustment messages for both Grim and ACA", true);
    public final Switch loggingLag = option("Grim", "Log Corrections", "Log server position and velocity corrections", false);

    public final Switch fastSwitch = option("ACA", "Fast Switch", "Send intermediate hotbar selections", false);
    public final Switch aimStep = option("ACA", "Aim Step", "Adjust isolated yaw or pitch steps", true);
    public final Switch equalRotation = option("ACA", "Equal Rotation", "Adjust identical consecutive rotations", false);
    public final Switch perfectRotation = option("ACA", "Perfect Rotation", "Adjust exact 0.1 or 0.25 degree rotation multiples", true);

    private static final List<Packet<?>> bufferedPackets = new CopyOnWriteArrayList<>();
    private static boolean inboundDelayActive;
    private static boolean rotationAdjustmentsSuppressed;
    private static boolean sprintingStarted;
    private static float lastSentYaw;
    private boolean sprintCommandSeen;
    private int previousSelectedSlot;
    private int lastSelectedSlot;
    private float lastYaw;
    private float lastPitch;
    private boolean perfectRotationInitialized;
    private boolean teleportRotationPending;

    public Disabler() {
        super(Category.Misc, "Disabler", "ABCDEFG");
    }

    private static Switch option(String category, String name, String description, boolean defaultValue) {
        return new Switch(name, description, defaultValue) {
            @Override
            public String category() {
                return category;
            }
        };
    }

    @Override
    public void load(JsonObject root) {
        JsonObject original = root.getAsJsonObject(mod.name);
        if (original == null) {
            return;
        }
        JsonObject settings = original.deepCopy();
        copyLegacySetting(settings, badPacketsA, "BadPackets A");
        copyLegacySetting(settings, badPacketsB, "BadPackets B");
        copyLegacySetting(settings, badPacketsD, "BadPackets D");
        copyLegacySetting(settings, badPacketsF, "BadPackets F");
        copyLegacySetting(settings, badPacketsP, "BadPackets P");
        copyLegacySetting(settings, badPacketsW, "BadPackets W");
        copyLegacySetting(settings, badPacketsX, "BadPackets X");
        copyLegacySetting(settings, badPacketsY, "BadPackets Y");
        copyLegacySetting(settings, inventory, "Inventory");
        copyLegacySetting(settings, aimDuplicateLook, "AimDuplicateLook");
        copyLegacySetting(settings, grimPost, "GrimPost");
        copyLegacySetting(settings, showLogging, "ShowLogging");
        copyLegacySetting(settings, loggingLag, "LoggingLag");
        copyLegacySetting(settings, fastSwitch, "FastSwitch");
        copyLegacySetting(settings, aimStep, "AimStep");
        copyLegacySetting(settings, equalRotation, "equalRotation");
        JsonObject migrated = new JsonObject();
        migrated.add(mod.name, settings);
        super.load(migrated);
    }

    private static void copyLegacySetting(JsonObject settings, Switch option, String oldName) {
        if (!settings.has(option.getLabel()) && settings.has(oldName)) {
            settings.add(option.getLabel(), settings.get(oldName));
        }
    }

    @Override
    public void onEnable() {
        perfectRotationInitialized = false;
        teleportRotationPending = false;
    }

    public static float wrapAngleTo(float angle, float reference) {
        while (angle - reference > 180.0F) {
            angle -= 360.0F;
        }
        while (angle - reference < -180.0F) {
            angle += 360.0F;
        }
        return angle;
    }

    public static void setRotationAdjustmentsSuppressed(boolean suppressed) {
        rotationAdjustmentsSuppressed = suppressed;
    }

    public static boolean shouldDelayInboundPackets() {
        ModuleManager modules = Southside.INSTANCE.getModuleManager();
        NoFall noFall = modules.getModuleByClass(NoFall.class);
        GrimFly grimFly = modules.getModuleByClass(GrimFly.class);
        Disabler disabler = modules.getModuleByClass(Disabler.class);
        boolean flyingWithoutDelay = grimFly.isEnabled() && grimFly.tickCounter % 2 == 0
                && (grimFly.tickCounter >= 20 || grimFly.tickCounter % 4 == 0);
        boolean shouldDelay = disabler.isEnabled() && grimPost.getValue()
                && !flyingWithoutDelay && !(noFall.isEnabled() && noFall.isAwaitingCorrection());
        if (inboundDelayActive && !shouldDelay) {
            inboundDelayActive = false;
            mc.execute(Disabler::flushBufferedPackets);
        }
        inboundDelayActive = shouldDelay;
        return shouldDelay;
    }

    public static boolean isGameplayScreen() {
        return mc.player != null
                && !(mc.screen instanceof LevelLoadingScreen)
                && !(mc.screen instanceof DeathScreen);
    }

    public static void bufferInboundPacket(Packet<?> packet) {
        bufferedPackets.add(packet);
    }

    public static void flushBufferedPackets() {
        for (Packet<?> packet : bufferedPackets) {
            if (mc.getConnection() == null || ServerPacketManager.queuePacket(packet)) {
                continue;
            }
            PacketEvent event = new PacketEvent(
                    PacketDirection.RECEIVE, packet, mc.getConnection().getConnection());
            Southside.INSTANCE.getEventBus().postCancellable(event);
            if (!event.isCancelled()) {
                try {
                    PacketUtils.sendOrQueuePacket(packet);
                } catch (IllegalStateException exception) {
                    Southside.LOGGER.warn(
                            "Failed to handle packet (likely team-related): {}", exception.getMessage());
                }
            }
        }
        bufferedPackets.clear();
    }

    @EventHandler
    public void onSetWorld(SetWorldEvent event) {
        sprintingStarted = false;
        lastSelectedSlot = -1;
        perfectRotationInitialized = false;
        teleportRotationPending = false;
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (mc.player == null) {
            return;
        }
        Packet<?> packet = event.getPacket();
        if (event.getDirection() != PacketDirection.SEND) {
            if (packet instanceof ClientboundPlayerPositionPacket correction && loggingLag.getValue()) {
                logPositionCorrection(correction.change());
            }
            return;
        }
        if (packet instanceof ServerboundAcceptTeleportationPacket) {
            teleportRotationPending = true;
        }
        if (packet instanceof ServerboundMovePlayerPacket movement && !rotationAdjustmentsSuppressed) {
            if (!movement.hasRotation()) {
                return;
            }
            applyPerfectRotation(movement);
            adjustRotation(movement, event);
        }
        if (packet instanceof ServerboundContainerClickPacket click && badPacketsP.getValue()
                && !isValidClickButton(click.clickType(), click.buttonNum())) {
            cancelWithCaution(event, "§7BadPacketP detected!");
        }
        if (packet instanceof ServerboundInteractPacket interaction) {
            filterEntityInteraction(interaction, event);
        }
        if (packet instanceof ServerboundContainerSlotStateChangedPacket slot && badPacketsY.getValue()
                && (slot.slotId() < 0 || slot.slotId() > 8)) {
            cancelWithCaution(event, "§7BadPacketsY detected!");
        }
        if (packet instanceof ServerboundSetCarriedItemPacket slot) {
            handleSelectedSlot(slot, event);
        }
        if (packet instanceof ClientboundSetHeldSlotPacket slot
                && (badPacketsA.getValue() || fastSwitch.getValue())) {
            lastSelectedSlot = slot.slot();
        }
        if (inventory.getValue() && !InvManager.isSilentClickInProgress() && isPlayerInventoryPacket(packet)) {
            resendInventoryPacket(packet, event);
        }
        if (packet instanceof ServerboundPlayerCommandPacket command && !InvManager.isSilentClickInProgress()) {
            filterSprintCommand(command.getAction(), event);
        }
    }

    private void adjustRotation(ServerboundMovePlayerPacket packet, PacketEvent event) {
        if (badPacketsD.getValue() && (packet.xRot > 90.0F || packet.xRot < -90.0F)) {
            logRotationIssue("§7BadPacketD detected!");
            event.cancel();
        }
        if (aimStep.getValue()) {
            double yawDifference = (double) lastSentYaw - packet.yRot;
            double yawDelta = Math.abs(((yawDifference + 180.0) % 360.0 + 360.0) % 360.0 - 180.0);
            double pitchDelta = Math.abs(lastPitch - packet.xRot);
            if (DeltaThreshold.isSuspicious(yawDelta, pitchDelta)) {
                packet.yRot += 1.0E-4F;
                logRotationIssue("§7AimStep detected!");
            }
            if (DeltaThreshold.isSuspicious(pitchDelta, yawDelta)) {
                nudgePitch(packet);
            }
        }
        if (equalRotation.getValue() && lastYaw - packet.yRot == 0.0F && lastPitch - packet.xRot == 0.0F) {
            packet.yRot += 0.001F;
            nudgePitch(packet);
            logRotationIssue("§7equalRotation detected!");
        }
        if (aimDuplicateLook.getValue() && packet.yRot == lastYaw && packet.xRot == lastPitch && packet.yRot != 0.0F) {
            packet.yRot += RandomUtils.generateRandomFloat(1.0E-4F, 0.001F);
        }
        if (packet.hasRot) {
            lastPitch = packet.xRot;
            lastSentYaw = packet.yRot;
        }
        lastYaw = packet.yRot;
    }

    private void applyPerfectRotation(ServerboundMovePlayerPacket packet) {
        boolean teleportRotation = teleportRotationPending;
        teleportRotationPending = false;
        if (!perfectRotationInitialized) {
            perfectRotationInitialized = true;
            return;
        }
        if (!perfectRotation.getValue() || teleportRotation
                || !Float.isFinite(packet.yRot) || !Float.isFinite(packet.xRot)
                || !Float.isFinite(lastSentYaw) || !Float.isFinite(lastPitch)) {
            return;
        }
        // Apply the new option first; the original AimStep logic still handles the resulting rotation.
        float yaw = adjustPerfectRotation(packet.yRot, lastSentYaw, true);
        float pitch = adjustPerfectRotation(packet.xRot, lastPitch, false);
        if (yaw != packet.yRot || pitch != packet.xRot) {
            packet.yRot = yaw;
            packet.xRot = pitch;
            logRotationIssue("Adjusted ACA Perfect Rotation");
        }
    }

    private static float adjustPerfectRotation(float angle, float previous, boolean yaw) {
        if (!yaw && (angle < -90.0F || angle > 90.0F)) {
            return angle;
        }
        float current = yaw ? Mth.wrapDegrees(angle) : angle;
        float reference = yaw ? Mth.wrapDegrees(previous) : previous;
        double difference = (double) current - reference;
        double delta = Math.abs(yaw ? Mth.wrapDegrees(difference) : difference);
        if (delta <= 1.0E-10 || !isRotationMultiple(delta, 0.1) && !isRotationMultiple(delta, 0.25)) {
            return angle;
        }
        // Keep the original yaw revolution; wrapping the outgoing value creates a full-circle jump.
        float step = Math.max(1.0E-4F, Math.ulp(angle));
        if (step >= 0.25F) {
            // Float precision cannot express a finer adjustment at this magnitude.
            return angle;
        }
        float adjusted = angle + step;
        if (!yaw && adjusted > 90.0F) {
            adjusted = angle - step;
        }
        return adjusted;
    }

    private static boolean isRotationMultiple(double delta, double step) {
        double multiple = delta / step;
        return Math.abs(multiple - Math.rint(multiple)) <= 1.0E-10;
    }

    private static void nudgePitch(ServerboundMovePlayerPacket packet) {
        packet.xRot += packet.xRot == 90.0F ? -1.0E-4F : 1.0E-4F;
    }

    private static boolean isValidClickButton(ClickType action, int button) {
        return switch (action) {
            case PICKUP, QUICK_MOVE, CLONE -> button >= 0 && button <= 2;
            case SWAP -> button >= 0 && button <= 8 || button == 40;
            case THROW -> button == 0 || button == 1;
            case QUICK_CRAFT -> button >= 0 && button <= 10 && button != 3 && button != 7;
            case PICKUP_ALL -> button == 0;
        };
    }

    private void filterEntityInteraction(ServerboundInteractPacket packet, PacketEvent event) {
        if (badPacketsB.getValue() && packet.entityId == mc.player.getId()) {
            cancelWithCaution(event, "§7BadPacketB detected!");
        }
        if (badPacketsW.getValue() && mc.level != null && mc.level.getEntity(packet.entityId) == null) {
            cancelWithCaution(event, "§7BadPacketsW detected!");
        }
    }

    private void handleSelectedSlot(ServerboundSetCarriedItemPacket packet, PacketEvent event) {
        int selectedSlot = packet.getSlot();
        if (badPacketsA.getValue() || fastSwitch.getValue()) {
            if (lastSelectedSlot == selectedSlot && !fastSwitch.getValue()) {
                event.cancel();
            }
            lastSelectedSlot = selectedSlot;
        }
        if (!fastSwitch.getValue()) {
            return;
        }
        lastSelectedSlot = previousSelectedSlot;
        previousSelectedSlot = selectedSlot;
        if (lastSelectedSlot == selectedSlot
                || lastSelectedSlot == 0 && selectedSlot == 8
                || lastSelectedSlot == 8 && selectedSlot == 0) {
            return;
        }
        event.cancel();
        int direction = Integer.compare(selectedSlot, lastSelectedSlot);
        for (int slot = lastSelectedSlot + direction; slot != selectedSlot; slot += direction) {
            PacketUtils.sendPacketNoEvent(new ServerboundSetCarriedItemPacket(slot));
        }
        PacketUtils.sendPacketNoEvent(packet);
    }

    private boolean isPlayerInventoryPacket(Packet<?> packet) {
        int syncId = mc.player.inventoryMenu.containerId;
        return packet instanceof ServerboundContainerClickPacket click && click.containerId() == syncId
                || packet instanceof ServerboundContainerClosePacket close && close.getContainerId() == syncId;
    }

    private void resendInventoryPacket(Packet<?> packet, PacketEvent event) {
        event.cancel();
        if (mc.player.wasSprinting) {
            PacketUtils.sendPacket(new ServerboundPlayerCommandPacket(mc.player, Action.STOP_SPRINTING));
        }
        PacketUtils.sendPacketNoEvent(packet);
        if (mc.player.wasSprinting && mc.player.isSprinting()) {
            PacketUtils.sendPacket(new ServerboundPlayerCommandPacket(mc.player, Action.START_SPRINTING));
        }
    }

    private void filterSprintCommand(Action mode, PacketEvent event) {
        if (mode != Action.START_SPRINTING && mode != Action.STOP_SPRINTING) {
            return;
        }
        boolean starting = mode == Action.START_SPRINTING;
        if (badPacketsF.getValue()) {
            if (sprintingStarted == starting) {
                cancelWithCaution(event, starting
                        ? "§7BadPacketF(BadSprintingPacket) detected!"
                        : "§7BadPacketF(BadStopSprintingPacket) detected!");
                return;
            }
            sprintingStarted = starting;
        }
        if (badPacketsX.getValue()) {
            if (sprintCommandSeen) {
                cancelWithCaution(event, "§7BadPacketX detected!");
            }
            sprintCommandSeen = true;
        }
    }

    private void cancelWithCaution(PacketEvent event, String message) {
        if (showLogging.getValue()) {
            sendChatCaution(message);
        }
        event.cancel();
    }

    private void logRotationIssue(String message) {
        if (showLogging.getValue()) {
            sendChatPrefix(message);
        }
    }

    private static void logPositionCorrection(PositionMoveRotation correction) {
        Vec3 position = correction.position();
        Vec3 velocity = correction.deltaMovement();
        ChatUtils.info(String.format(
                "§fPos §7%.1f %.1f %.1f §7| §fVel §7%.2f %.2f %.2f §7| §fYaw §7%.1f §fPitch §7%.1f",
                position.x, position.y, position.z, velocity.x, velocity.y, velocity.z,
                correction.yRot(), correction.xRot()));
    }
}
