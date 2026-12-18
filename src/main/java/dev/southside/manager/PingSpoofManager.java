package dev.southside.manager;

import dev.southside.Southside;
import dev.southside.module.impl.player.Stealer;
import dev.southside.utils.MinecraftInstance;
import dev.southside.utils.network.DelayedPacket;
import java.util.concurrent.LinkedBlockingQueue;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;

public final class PingSpoofManager implements MinecraftInstance {
    public static final LinkedBlockingQueue<DelayedPacket> delayedPackets = new LinkedBlockingQueue<>();
    public static boolean delaying;

    private PingSpoofManager() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }

    public static void updateActiveState() {
        Stealer stealer = Southside.INSTANCE.getModuleManager().getModuleByClass(Stealer.class);
        if (stealer.instant.getValue()) {
            delaying = true;
        } else if (delaying) {
            delaying = false;
            synchronized (delayedPackets) {
                while (!delayedPackets.isEmpty()) {
                    DelayedPacket delayedPacket = delayedPackets.poll();
                    if (delayedPacket != null) {
                        applyPacket(delayedPacket);
                    }
                }
            }
        }
    }

    public static void tick() {
        updateActiveState();
        if (!delaying) {
            return;
        }
        synchronized (delayedPackets) {
            while (!delayedPackets.isEmpty()) {
                DelayedPacket delayedPacket = delayedPackets.peek();
                if (delayedPacket == null || System.currentTimeMillis() - delayedPacket.getQueuedAt() < 1000L) {
                    break;
                }
                delayedPackets.poll();
                applyPacket(delayedPacket);
            }
        }
    }

    private static void applyPacket(DelayedPacket delayedPacket) {
        try {
            delayedPacket.getPacket().handle(client.getConnection());
        } catch (Exception exception) {
            Southside.LOGGER.error("Unexpected error in PingSpoofManager", exception);
        }
    }

    public static boolean delayIfKeepAlive(Packet<?> packet) {
        if (delaying && packet instanceof ClientboundKeepAlivePacket) {
            delayedPackets.add(new DelayedPacket(packet));
            return true;
        }
        return false;
    }
}
