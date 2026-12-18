package dev.southside.utils.notebot;

import dev.southside.Southside;
import dev.southside.utils.types.Rotation;
import io.netty.channel.ChannelFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.phys.Vec3;

/** Transport evidence only. A successful channel write is not a server acceptance. */
public final class NoteBotTransport {
    private static volatile long generation;
    private static volatile boolean tracking;
    private static Connection connection;
    private static Vec3 position;
    private static Rotation rotation;

    private NoteBotTransport() { }

    public static void setTracking(boolean enabled) {
        tracking = false;
        invalidate();
        tracking = enabled;
    }

    public static boolean isTracking() {
        return tracking;
    }

    // Capture mutable movement fields before another module can reuse the packet.
    public static void observe(Connection source, Packet<?> packet, ChannelFuture future) {
        long epoch = generation;
        if (!tracking) return;
        ServerboundMovePlayerPacket move = packet instanceof ServerboundMovePlayerPacket p ? p : null;
        Vec3 pos = move != null && move.hasPosition()
                ? new Vec3(move.getX(0), move.getY(0), move.getZ(0)) : null;
        Rotation look = move != null && move.hasRotation()
                ? new Rotation(move.getYRot(0), move.getXRot(0)) : null;
        future.addListener(done -> Minecraft.getInstance().execute(() -> {
            var client = Minecraft.getInstance();
            if (!tracking || epoch != generation || client.getConnection() == null
                    || client.getConnection().getConnection() != source) return;
            if (connection != source) {
                connection = source;
                position = null;
                rotation = null;
            }
            if (!done.isSuccess()) {
                invalidate();
            } else {
                if (pos != null) position = pos;
                if (look != null) rotation = look;
            }
            Southside.INSTANCE.getEventBus().post(new Written(packet, done.isSuccess()));
        }));
    }

    // Called on the client thread after vanilla resolves relative teleport flags.
    public static void invalidate() {
        generation++;
        connection = null;
        position = null;
        rotation = null;
    }

    public static Rotation rotation() { return rotation; }
    public static Vec3 position() { return position; }

    public record Written(Packet<?> packet, boolean success) { }
    public record Applied(Packet<?> packet) { }
}
