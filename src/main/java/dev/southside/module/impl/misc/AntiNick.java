package dev.southside.module.impl.misc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.southside.Southside;
import dev.southside.event.Stage;
import dev.southside.event.events.GameJoinPostEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.event.events.UnknownCustomPayloadEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.network.CustomPayloadManager;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * Reveals real names behind HeyPixel nicks.
 *
 * <p>The server pushes player info (real name + UUID) on the {@code heypixel:s2cevent} channel.
 * When a UUID in that data belongs to a tab-list entry whose profile name differs, that entry is nicked.
 */
public class AntiNick extends Module {
   public static final Identifier CHANNEL = Identifier.fromNamespaceAndPath("heypixel", "s2cevent");

   /** tab name (nick) -> real name */
   private static final Map<String, String> NICKED_PLAYERS = new ConcurrentHashMap<>();

   private final List<Function<byte[], String>> decoders = List.of(
      AntiNick::decodeLobby, AntiNick::decodeGame, AntiNick::decodeZlib, AntiNick::decodeJsonStart, AntiNick::decodeRaw
   );

   public AntiNick() {
      super(Category.Misc, "AntiNick", "显示花雨庭 Nick 玩家的真实名字");
   }

   /**
    * Register the channel so vanilla keeps the payload bytes instead of discarding them as unknown.
    * No receiver is registered, so Fabric does not advertise the channel to the server; the payload
    * falls through to {@code warnOnUnknownPayload}, where {@link UnknownCustomPayloadEvent} fires.
    * Must run during mod initialization, before any connection is made.
    */
   public static void registerPayloadType(RegisterPayloadHandlersEvent event) {
      event.registrar("1").optional().playToClient(
         new CustomPacketPayload.Type<>(CHANNEL), CustomPayloadManager.RawPayload.codecForChannel(CHANNEL),
         (payload, context) -> {
            if (Southside.INSTANCE != null) Southside.INSTANCE.getEventBus().dispatch(new UnknownCustomPayloadEvent(payload));
         }
      );
   }

   public static boolean isNicked(Player player) {
      return player != null && isNickedName(player.getGameProfile().name());
   }

   public static boolean isNickedName(String tabName) {
      return tabName != null && isActive() && NICKED_PLAYERS.containsKey(tabName);
   }

   public static String getRealName(String tabName) {
      return tabName == null ? null : NICKED_PLAYERS.get(tabName);
   }

   public static String getRealName(Player player) {
      return player == null ? null : NICKED_PLAYERS.get(player.getGameProfile().name());
   }

   private static boolean isActive() {
      AntiNick module = Southside.INSTANCE.getModuleManager().getModuleByClass(AntiNick.class);
      return module.enabled.getValue();
   }

   @Override
   public void onEnable() {
      NICKED_PLAYERS.clear();
   }

   @EventHandler
   public void onGameJoin(GameJoinPostEvent event) {
      NICKED_PLAYERS.clear();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      ClientPacketListener network = mc.getConnection();
      if (event.state != Stage.PRE || network == null || NICKED_PLAYERS.isEmpty()) {
         return;
      }
      for (PlayerInfo entry : network.getOnlinePlayers()) {
         String tabName = entry.getProfile().name();
         String realName = NICKED_PLAYERS.get(tabName);
         if (realName != null) {
            entry.setTabListDisplayName(Component.literal("§d[Nick] §f| " + tabName + " §b(" + realName + ")§r"));
         }
      }
   }

   @EventHandler
   public void onCustomPayload(UnknownCustomPayloadEvent event) {
      if (event.customPayload instanceof CustomPayloadManager.RawPayload payload && CHANNEL.equals(payload.channel)) {
         FriendlyByteBuf buffer = payload.data;
         byte[] data = new byte[buffer.readableBytes()];
         buffer.getBytes(buffer.readerIndex(), data);
         handlePayload(data);
      }
   }

   private void handlePayload(byte[] data) {
      if (data.length == 0) {
         return;
      }
      String json = null;
      for (Function<byte[], String> decoder : decoders) {
         json = decoder.apply(data);
         if (isProbablyJson(json)) {
            break;
         }
      }
      if (!isProbablyJson(json)) {
         return;
      }
      try {
         JsonObject root = JsonParser.parseString(json).getAsJsonObject();
         readPlayers(root, "players", false);
         readPlayers(root, "data", true);
      } catch (RuntimeException ignored) {
         // Not every s2cevent payload carries player data.
      }
   }

   /** @param requireIdentity skip entries that carry neither "name" nor "uuid" (the "data" map mixes in other objects) */
   private void readPlayers(JsonObject root, String key, boolean requireIdentity) {
      if (!root.has(key) || !root.get(key).isJsonObject()) {
         return;
      }
      for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject(key).entrySet()) {
         if (!entry.getValue().isJsonObject()) {
            continue;
         }
         JsonObject player = entry.getValue().getAsJsonObject();
         if (requireIdentity && !player.has("name") && !player.has("uuid")) {
            continue;
         }
         String name = player.has("name") ? player.get("name").getAsString() : "Unknown";
         String uuid = player.has("uuid") ? player.get("uuid").getAsString() : entry.getKey();
         recordPlayer(name, uuid);
      }
   }

   private void recordPlayer(String realName, String uuid) {
      ClientPacketListener network = mc.getConnection();
      if (network == null) {
         return;
      }
      String wantedId = uuid.replace("-", "");
      for (PlayerInfo entry : network.getOnlinePlayers()) {
         UUID id = entry.getProfile().id();
         if (id == null || !id.toString().replace("-", "").equalsIgnoreCase(wantedId)) {
            continue;
         }
         String tabName = entry.getProfile().name();
         if (tabName != null && !tabName.equals(realName)) {
            NICKED_PLAYERS.putIfAbsent(tabName, realName);
         }
         return;
      }
   }

   private static boolean isProbablyJson(String value) {
      if (value == null) {
         return false;
      }
      String trimmed = value.trim();
      return trimmed.startsWith("{") || trimmed.startsWith("[");
   }

   // Lobby packets: 0xFA marker, 4 header bytes, then a zlib stream.
   private static String decodeLobby(byte[] data) {
      if (data.length < 6 || (data[0] & 0xFF) != 0xFA || !isZlibHeaderAt(data, 5)) {
         return null;
      }
      return decompressZlib(data, 5);
   }

   // In-game packets: 0xE9 marker followed by plain UTF-8 JSON.
   private static String decodeGame(byte[] data) {
      if (data.length < 2 || (data[0] & 0xFF) != 0xE9) {
         return null;
      }
      return decodeUtf8(data, 1);
   }

   private static String decodeZlib(byte[] data) {
      for (int i = 0; i < data.length - 1; i++) {
         if (isZlibHeaderAt(data, i)) {
            return decompressZlib(data, i);
         }
      }
      return null;
   }

   private static String decodeJsonStart(byte[] data) {
      for (int i = 0; i < data.length; i++) {
         if (data[i] == '{' || data[i] == '[') {
            return decodeUtf8(data, i);
         }
      }
      return null;
   }

   private static String decodeRaw(byte[] data) {
      return decodeUtf8(data, 0);
   }

   private static boolean isZlibHeaderAt(byte[] data, int offset) {
      if (offset >= data.length - 1) {
         return false;
      }
      int cmf = data[offset] & 0xFF;
      int flg = data[offset + 1] & 0xFF;
      return cmf == 0x78 && (flg == 0x01 || flg == 0x9C || flg == 0xDA);
   }

   private static String decompressZlib(byte[] data, int offset) {
      Inflater inflater = new Inflater();
      inflater.setInput(data, offset, data.length - offset);
      ByteArrayOutputStream output = new ByteArrayOutputStream();
      byte[] chunk = new byte[8192];
      try {
         int length;
         while (!inflater.finished() && (length = inflater.inflate(chunk)) != 0) {
            output.write(chunk, 0, length);
         }
         return output.toString(StandardCharsets.UTF_8);
      } catch (DataFormatException exception) {
         return null;
      } finally {
         inflater.end();
      }
   }

   private static String decodeUtf8(byte[] data, int offset) {
      return offset >= data.length ? null : new String(data, offset, data.length - offset, StandardCharsets.UTF_8);
   }
}
