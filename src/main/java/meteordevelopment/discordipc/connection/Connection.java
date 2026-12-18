package meteordevelopment.discordipc.connection;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.UUID;
import java.util.function.Consumer;
import meteordevelopment.discordipc.Opcode;
import meteordevelopment.discordipc.Packet;

public abstract class Connection {
   private static final String[] UNIX_TEMP_PATHS = {"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"};

   public void write(Opcode opcode, JsonObject data) {
      data.addProperty("nonce", UUID.randomUUID().toString());
      byte[] bytes = data.toString().getBytes();
      ByteBuffer packet = ByteBuffer.allocate(bytes.length + 8);
      packet.putInt(Integer.reverseBytes(opcode.ordinal()));
      packet.putInt(Integer.reverseBytes(bytes.length));
      packet.put(bytes);
      packet.rewind();
      this.write(packet);
   }

   public abstract void close();

   public static Connection open(Consumer<Packet> callback) {
      String os = System.getProperty("os.name").toLowerCase();
      if (os.contains("win")) {
         for (int i = 0; i < 10; i++) {
            try {
               return new WinConnection("\\\\?\\pipe\\discord-ipc-" + i, callback);
            } catch (IOException ignored) {
            }
         }
      } else {
         String runtimeDirectory = null;

         for (String variable : UNIX_TEMP_PATHS) {
            runtimeDirectory = System.getenv(variable);
            if (runtimeDirectory != null) {
               break;
            }
         }

         if (runtimeDirectory == null) {
            runtimeDirectory = "/tmp";
         }

         String socketPrefix = runtimeDirectory + "/discord-ipc-";

         for (int j = 0; j < 10; j++) {
            try {
               return new UnixConnection(socketPrefix + j, callback);
            } catch (IOException ignored) {
            }
         }
      }

      return null;
   }

   protected abstract void write(ByteBuffer buffer);
}
