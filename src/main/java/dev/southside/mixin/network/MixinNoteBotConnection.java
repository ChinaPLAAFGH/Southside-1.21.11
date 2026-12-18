package dev.southside.mixin.network;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.southside.utils.notebot.NoteBotTransport;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelPromise;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Connection.class)
public abstract class MixinNoteBotConnection {
    @WrapOperation(method = "doSendPacket", at = @At(value = "INVOKE",
            target = "Lio/netty/channel/Channel;writeAndFlush(Ljava/lang/Object;)Lio/netty/channel/ChannelFuture;", remap = false))
    private ChannelFuture observeFlushedWrite(Channel channel, Object message, Operation<ChannelFuture> original) {
        ChannelFuture result = original.call(channel, message);
        NoteBotTransport.observe((Connection) (Object) this, (Packet<?>) message, result);
        return result;
    }

    // Normal sends use the promise overloads in 1.21.11. A void promise cannot
    // notify listeners; unvoid keeps Netty's failure propagation and exposes completion.
    @WrapOperation(method = "doSendPacket", at = {
            @At(value = "INVOKE", target = "Lio/netty/channel/Channel;writeAndFlush(Ljava/lang/Object;Lio/netty/channel/ChannelPromise;)Lio/netty/channel/ChannelFuture;", remap = false),
            @At(value = "INVOKE", target = "Lio/netty/channel/Channel;write(Ljava/lang/Object;Lio/netty/channel/ChannelPromise;)Lio/netty/channel/ChannelFuture;", remap = false)
    }, require = 2, allow = 2)
    private ChannelFuture observePromisedWrite(Channel channel, Object message, ChannelPromise promise,
                                               Operation<ChannelFuture> original) {
        if (!NoteBotTransport.isTracking()) return original.call(channel, message, promise);
        ChannelFuture result = original.call(channel, message, promise.unvoid());
        NoteBotTransport.observe((Connection) (Object) this, (Packet<?>) message, result);
        return result;
    }

    @WrapOperation(method = "doSendPacket", at = @At(value = "INVOKE",
            target = "Lio/netty/channel/Channel;write(Ljava/lang/Object;)Lio/netty/channel/ChannelFuture;", remap = false))
    private ChannelFuture observeWrite(Channel channel, Object message, Operation<ChannelFuture> original) {
        ChannelFuture result = original.call(channel, message);
        NoteBotTransport.observe((Connection) (Object) this, (Packet<?>) message, result);
        return result;
    }
}
