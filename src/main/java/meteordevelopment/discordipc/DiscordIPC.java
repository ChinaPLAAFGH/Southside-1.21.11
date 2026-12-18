package meteordevelopment.discordipc;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.lang.management.ManagementFactory;
import java.util.function.BiConsumer;
import meteordevelopment.discordipc.connection.Connection;

public class DiscordIPC {
   private static final Gson GSON = new Gson();
   private static BiConsumer<Integer, String> errorHandler = DiscordIPC::printError;
   private static Connection connection;
   private static Runnable onReady;
   private static boolean ready;
   private static JsonObject pendingActivity;
   private static IPCUser user;

   public static boolean start(long applicationId, Runnable readyCallback) {
      connection = Connection.open(DiscordIPC::handlePacket);
      if (connection == null) {
         return false;
      }

      onReady = readyCallback;
      JsonObject handshake = new JsonObject();
      handshake.addProperty("v", 1);
      handshake.addProperty("client_id", Long.toString(applicationId));
      connection.write(Opcode.Handshake, handshake);
      return true;
   }

   private static void pushActivity() {
      JsonObject args = new JsonObject();
      args.addProperty("pid", getProcessId());
      args.add("activity", pendingActivity);
      JsonObject command = new JsonObject();
      command.addProperty("cmd", "SET_ACTIVITY");
      command.add("args", args);
      connection.write(Opcode.Frame, command);
      pendingActivity = null;
   }

   private static void handlePacket(Packet packet) {
      JsonObject data = packet.data();
      if (packet.opcode() == Opcode.Close) {
         if (errorHandler != null) {
            errorHandler.accept(data.get("code").getAsInt(), data.get("message").getAsString());
         }

         stop();
      } else if (packet.opcode() == Opcode.Frame) {
         if (data.has("evt") && data.get("evt").getAsString().equals("ERROR")) {
            JsonObject error = data.getAsJsonObject("data");
            if (errorHandler != null) {
               errorHandler.accept(error.get("code").getAsInt(), error.get("message").getAsString());
            }
         } else if (data.has("cmd") && data.get("cmd").getAsString().equals("DISPATCH")) {
            ready = true;
            user = GSON.fromJson(data.getAsJsonObject("data").getAsJsonObject("user"), IPCUser.class);
            if (onReady != null) {
               onReady.run();
            }

            if (pendingActivity != null) {
               pushActivity();
            }
         }
      }
   }

   private static void printError(int code, String message) {
      System.err.println("Discord IPC error " + code + " with message: " + message);
   }

   public static boolean isConnected() {
      return connection != null;
   }

   public static void stop() {
      if (connection != null) {
         connection.close();
         connection = null;
         onReady = null;
         ready = false;
         pendingActivity = null;
         user = null;
      }
   }

   public static IPCUser getUser() {
      return user;
   }

   public static void setActivity(RichPresence activity) {
      if (connection != null) {
         pendingActivity = activity.toJson();
         if (ready) {
            pushActivity();
         }
      }
   }

   public static void setErrorHandler(BiConsumer<Integer, String> handler) {
      errorHandler = handler;
   }

   private static int getProcessId() {
      String name = ManagementFactory.getRuntimeMXBean().getName();
      return Integer.parseInt(name.substring(0, name.indexOf('@')));
   }
}
