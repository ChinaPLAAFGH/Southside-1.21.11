package meteordevelopment.discordipc.connection;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.util.function.Consumer;
import meteordevelopment.discordipc.Opcode;
import meteordevelopment.discordipc.Packet;

public class WinConnection extends Connection {
   private final RandomAccessFile pipe;
   private final Consumer<Packet> callback;

   @Override
   public void close() {
      try {
         this.pipe.close();
      } catch (IOException ioException) {
         ioException.printStackTrace();
      }
   }

   private void readLoop() {
      ByteBuffer intBuffer = ByteBuffer.allocate(Integer.BYTES);

      try {
         while (true) {
            this.readFully(intBuffer);
            Opcode opcode = Opcode.valueOf(Integer.reverseBytes(intBuffer.getInt(0)));
            this.readFully(intBuffer);
            int length = Integer.reverseBytes(intBuffer.getInt(0));
            ByteBuffer dataBuffer = ByteBuffer.allocate(length);
            this.readFully(dataBuffer);
            String data = Charset.defaultCharset().decode(dataBuffer.rewind()).toString();
            this.callback.accept(new Packet(opcode, JsonParser.parseString(data).getAsJsonObject()));
         }
      } catch (Exception ignored) {
      }
   }

   WinConnection(String name, Consumer<Packet> callback) throws IOException {
      this.pipe = new RandomAccessFile(name, "rw");
      this.callback = callback;
      Thread readThread = new Thread(this::readLoop, "Discord IPC - Read thread");
      readThread.start();
   }

   @Override
   protected void write(ByteBuffer buffer) {
      try {
         this.pipe.write(buffer.array());
      } catch (IOException ioException) {
         ioException.printStackTrace();
      }
   }

   private void readFully(ByteBuffer buffer) throws IOException {
      buffer.rewind();

      while (this.pipe.length() < buffer.remaining()) {
         Thread.onSpinWait();

         try {
            Thread.sleep(100L);
         } catch (InterruptedException interruptedException) {
            interruptedException.printStackTrace();
         }
      }

      while (buffer.hasRemaining()) {
         this.pipe.getChannel().read(buffer);
      }
   }
}
