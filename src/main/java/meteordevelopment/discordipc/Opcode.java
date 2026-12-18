package meteordevelopment.discordipc;

public enum Opcode {
   Handshake,
   Frame,
   Close,
   Ping,
   Pong;

   private static final Opcode[] VALUES = values();

   public static Opcode valueOf(int id) {
      return VALUES[id];
   }
}
