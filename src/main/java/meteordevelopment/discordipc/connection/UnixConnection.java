package meteordevelopment.discordipc.connection;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.SocketChannel;
import java.nio.charset.Charset;
import java.util.function.Consumer;
import meteordevelopment.discordipc.Opcode;
import meteordevelopment.discordipc.Packet;

public class UnixConnection extends Connection {
   private final Selector selector = Selector.open();
   private final SocketChannel socketChannel;
   private final Consumer<Packet> callback;

   @Override
   protected void write(ByteBuffer buffer) {
      try {
         this.socketChannel.write(buffer);
      } catch (IOException ioException) {
         ioException.printStackTrace();
      }
   }

   private void readLoop() {
      State state = State.Opcode;
      ByteBuffer intBuffer = ByteBuffer.allocate(Integer.BYTES);
      ByteBuffer dataBuffer = null;
      Opcode opcode = null;

      try {
         while (true) {
            this.selector.select();
            switch (state) {
               case Opcode:
                  this.socketChannel.read(intBuffer);
                  if (!intBuffer.hasRemaining()) {
                     opcode = Opcode.valueOf(Integer.reverseBytes(intBuffer.getInt(0)));
                     state = State.Length;
                     intBuffer.rewind();
                  }
                  break;
               case Length:
                  this.socketChannel.read(intBuffer);
                  if (!intBuffer.hasRemaining()) {
                     dataBuffer = ByteBuffer.allocate(Integer.reverseBytes(intBuffer.getInt(0)));
                     state = State.Data;
                     intBuffer.rewind();
                  }
                  break;
               case Data:
                  this.socketChannel.read(dataBuffer);
                  if (!dataBuffer.hasRemaining()) {
                     String data = Charset.defaultCharset().decode(dataBuffer.rewind()).toString();
                     this.callback.accept(new Packet(opcode, JsonParser.parseString(data).getAsJsonObject()));
                     dataBuffer = null;
                     state = State.Opcode;
                  }
            }
         }
      } catch (Exception ignored) {
      }
   }

   public UnixConnection(String name, Consumer<Packet> callback) throws IOException {
      this.socketChannel = SocketChannel.open(UnixDomainSocketAddress.of(name));
      this.callback = callback;
      this.socketChannel.configureBlocking(false);
      this.socketChannel.register(this.selector, SelectionKey.OP_READ);
      Thread readThread = new Thread(this::readLoop, "Discord IPC - Read thread");
      readThread.start();
   }

   @Override
   public void close() {
      try {
         this.selector.close();
         this.socketChannel.close();
      } catch (IOException ioException) {
         ioException.printStackTrace();
      }
   }

   private enum State {
      Opcode,
      Length,
      Data
   }
}
