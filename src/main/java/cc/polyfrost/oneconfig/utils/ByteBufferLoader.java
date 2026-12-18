package cc.polyfrost.oneconfig.utils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.ReadableByteChannel;
import java.nio.channels.SeekableByteChannel;
import org.lwjgl.system.MemoryUtil;

public class ByteBufferLoader {
   public static ByteBuffer readByteBuffer(ReadableByteChannel channel) throws IOException {
      ByteBuffer buffer = null;

      try {
         if (channel instanceof SeekableByteChannel seekableByteChannel) {
            SeekableByteChannel readChannel = seekableByteChannel;
            long requestedCapacity = seekableByteChannel.size() - seekableByteChannel.position() + 1L;
            buffer = MemoryUtil.memAlloc((int)Math.min(requestedCapacity, 2147483647L));

            while (readChannel.read(buffer) > 0) {
            }
         } else {
            buffer = MemoryUtil.memAlloc(4096);

            while (channel.read(buffer) != -1) {
               if (!buffer.hasRemaining()) {
                  long capacity = (long)buffer.capacity();
                  if (capacity == 2147483647L) {
                     break;
                  }

                  buffer = MemoryUtil.memRealloc(buffer, (int)Math.min(capacity + (capacity >> 1), 2147483647L));
               }
            }
         }

         return buffer;
      } catch (Throwable throwable) {
         MemoryUtil.memFree(buffer);
         throw throwable;
      }
   }

   public static ByteBuffer readStream(InputStream inputStream) throws IOException {
      return readByteBuffer(Channels.newChannel(inputStream));
   }
}
