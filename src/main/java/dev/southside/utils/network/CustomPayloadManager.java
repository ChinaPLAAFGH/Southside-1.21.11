package dev.southside.utils.network;

import dev.southside.event.Stage;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.TickEvent;
import dev.southside.utils.MinecraftInstance;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public class CustomPayloadManager implements MinecraftInstance {
   public static final List<Runnable> pendingTasks = new ArrayList<>();
   public static final List<Identifier> channels = new ArrayList<>();

   public static void addChannel(Identifier channel) {
      if (!channels.contains(channel)) {
         channels.add(channel);
      }
   }

   public static void sendPayload(Identifier channel, FriendlyByteBuf buffer) {
      if (client.getConnection() != null) {
         client.getConnection().send(new ServerboundCustomPayloadPacket(new CustomPayloadManager.RawPayload(channel, buffer)));
      }
   }

   public static void appendBuffer(FriendlyByteBuf target, FriendlyByteBuf source) {
      target.writeBytes(source.copy());
   }

   public static void checkSize(FriendlyByteBuf buffer) {
      int size = buffer.readableBytes();
      if (size < 0 || size > 1145140) {
         throw new IllegalArgumentException("Payload may not be larger than " + 1145140 + " bytes");
      }
   }

   public static void postTask(Runnable runnable) {
      pendingTasks.add(runnable);
   }

   @EventHandler(
      priority = 11451
   )
   public static void onTick(TickEvent event) {
      if (event.state == Stage.PRE && isInGame() && client.getConnection() != null) {
         for (Runnable runnable : pendingTasks) {
            runnable.run();
         }

         pendingTasks.clear();
      }
   }

   public static FriendlyByteBuf copyBufferAndClear(FriendlyByteBuf buffer) {
      checkSize(buffer);
      FriendlyByteBuf copy = new FriendlyByteBuf(Unpooled.buffer());
      copy.writeBytes(buffer.copy());
      buffer.skipBytes(buffer.readableBytes());
      return copy;
   }

   public static boolean isInGame() {
      return client != null && client.player != null && client.level != null;
   }

   public static class RawPayload implements CustomPacketPayload {
      public Identifier channel;
      public FriendlyByteBuf data;

      public static CustomPayloadManager.RawPayload create(Identifier channel, FriendlyByteBuf buffer) {
         return new CustomPayloadManager.RawPayload(channel, CustomPayloadManager.copyBufferAndClear(buffer));
      }

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return new Type<>(this.channel);
      }

      public static StreamCodec<FriendlyByteBuf, RawPayload> codecForChannel(Identifier channel) {
         return CustomPacketPayload.codec(RawPayload::write, buffer -> create(channel, buffer));
      }

      public RawPayload(Identifier channel, FriendlyByteBuf data) {
         this.channel = channel;
         this.data = data;
      }

      public void write(FriendlyByteBuf buffer) {
         CustomPayloadManager.appendBuffer(buffer, this.data);
      }
   }
}
