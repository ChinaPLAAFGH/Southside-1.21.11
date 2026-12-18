package dev.southside.utils.world;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.scores.PlayerTeam;
import org.jetbrains.annotations.Nullable;

/**
 * 床颜色与队伍颜色的映射。
 *
 * <p>方块层面：床的颜色由具体方块决定（{@code Blocks.RED_BED} 等），这里把 16 种
 * 床方块收敛到 BedWars 常见的 8 支队伍颜色。</p>
 *
 * <p>本方颜色：先扫身上皮革套的染色（服务器一般按队伍发），取不到再退回记分板
 * 队伍名/队伍颜色值。全取不到时返回 {@code null}，调用方视为「本方颜色未知」，
 * 不做过滤。</p>
 *
 * <p>每支队伍登记了多个候选色，因为服务器给皮甲染色可能用经典染料色
 * （{@code 0x993333}）也可能用聊天格式色（{@code 0xFF5555}），单套色板会让
 * 「灰」被最近的「粉」抢走。</p>
 */
public enum BedTeamColor {
   RED(ChatFormatting.RED, Blocks.RED_BED, "红", 0x993333, 0xFF5555),
   BLUE(ChatFormatting.BLUE, Blocks.BLUE_BED, "蓝", 0x334CB2, 0x5555FF),
   GREEN(ChatFormatting.GREEN, Blocks.LIME_BED, "绿", 0x667F33, 0x55FF55),
   YELLOW(ChatFormatting.YELLOW, Blocks.YELLOW_BED, "黄", 0xE5E533, 0xFFFF55),
   AQUA(ChatFormatting.AQUA, Blocks.CYAN_BED, "青", 0x4C7F99, 0x55FFFF),
   WHITE(ChatFormatting.WHITE, Blocks.WHITE_BED, "白", 0xFFFFFF),
   PINK(ChatFormatting.LIGHT_PURPLE, Blocks.PINK_BED, "粉", 0xF27FA5, 0xFF55FF),
   GRAY(ChatFormatting.DARK_GRAY, Blocks.GRAY_BED, "灰", 0x4C4C4C, 0xAAAAAA);

   private static final Map<Block, BedTeamColor> BY_BLOCK = new HashMap<>();
   private static final EquipmentSlot[] ARMOR_SLOTS = {
      EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
   };

   static {
      for (BedTeamColor color : values()) {
         BY_BLOCK.put(color.bedBlock, color);
      }
      // 非标准配色的床也归到最接近的队伍色
      BY_BLOCK.put(Blocks.GREEN_BED, GREEN);
      BY_BLOCK.put(Blocks.LIGHT_BLUE_BED, AQUA);
      BY_BLOCK.put(Blocks.MAGENTA_BED, PINK);
      BY_BLOCK.put(Blocks.PURPLE_BED, PINK);
      BY_BLOCK.put(Blocks.LIGHT_GRAY_BED, GRAY);
      BY_BLOCK.put(Blocks.BLACK_BED, GRAY);
   }

   private final ChatFormatting formatting;
   private final Block bedBlock;
   private final String chineseName;
   private final int[] candidateRgb;

   BedTeamColor(ChatFormatting formatting, Block bedBlock, String chineseName, int... candidateRgb) {
      this.formatting = formatting;
      this.bedBlock = bedBlock;
      this.chineseName = chineseName;
      this.candidateRgb = candidateRgb;
   }

   public ChatFormatting getFormatting() {
      return this.formatting;
   }

   public String getChineseName() {
      return this.chineseName;
   }

   /** 由床方块状态反推队伍颜色；不是床或未收录的配色返回 {@code null}。 */
   @Nullable
   public static BedTeamColor fromState(@Nullable BlockState state) {
      return state == null ? null : BY_BLOCK.get(state.getBlock());
   }

   /** 按 RGB 找最接近的队伍颜色（对每支队伍的所有候选色取最小值）。 */
   public static BedTeamColor fromRgb(int argb) {
      BedTeamColor nearest = null;
      int best = Integer.MAX_VALUE;
      for (BedTeamColor color : values()) {
         for (int candidate : color.candidateRgb) {
            int distance = distanceSquared(argb, candidate);
            if (distance < best) {
               best = distance;
               nearest = color;
            }
         }
      }
      return nearest;
   }

   /** 身上皮革套的染色值；没有染色皮革时返回 {@code -1}。 */
   public static int armorRgb() {
      Minecraft client = Minecraft.getInstance();
      if (client == null || client.player == null) {
         return -1;
      }

      for (EquipmentSlot slot : ARMOR_SLOTS) {
         DyedItemColor dyed = client.player.getItemBySlot(slot).get(DataComponents.DYED_COLOR);
         if (dyed != null) {
            return dyed.rgb();
         }
      }
      return -1;
   }

   /** 从身上皮革套的染色推断本方颜色；没有染色皮革时返回 {@code null}。 */
   @Nullable
   public static BedTeamColor fromArmor() {
      int rgb = armorRgb();
      return rgb < 0 ? null : fromRgb(rgb);
   }

   /** 从记分板队伍名里找颜色关键字，例如 {@code bedwars_red}、{@code 蓝队}。 */
   @Nullable
   public static BedTeamColor fromTeamName(@Nullable String teamName) {
      if (teamName == null || teamName.isEmpty()) {
         return null;
      }

      String lower = teamName.toLowerCase(Locale.ROOT);
      for (BedTeamColor color : values()) {
         if (lower.contains(color.name().toLowerCase(Locale.ROOT)) || teamName.contains(color.chineseName)) {
            return color;
         }
      }
      return null;
   }

   /** 判断本方队伍颜色。取不到时返回 {@code null}。 */
   @Nullable
   public static BedTeamColor ownTeam() {
      Minecraft client = Minecraft.getInstance();
      if (client == null || client.player == null) {
         return null;
      }

      BedTeamColor byArmor = fromArmor();
      if (byArmor != null) {
         return byArmor;
      }

      PlayerTeam team = scoreboardTeam(client);
      if (team == null) {
         return null;
      }

      BedTeamColor byName = fromTeamName(team.getName());
      if (byName != null) {
         return byName;
      }

      int colorValue = client.player.getTeamColor();
      BedTeamColor byColor = fromColorValue(colorValue);
      return byColor != null ? byColor : fromRgb(colorValue);
   }

   private static int distanceSquared(int first, int second) {
      int dr = (first >> 16 & 0xFF) - (second >> 16 & 0xFF);
      int dg = (first >> 8 & 0xFF) - (second >> 8 & 0xFF);
      int db = (first & 0xFF) - (second & 0xFF);
      return dr * dr + dg * dg + db * db;
   }

   @Nullable
   private static BedTeamColor fromColorValue(int rgb) {
      for (BedTeamColor color : values()) {
         if (color.formatting.getColor() == rgb) {
            return color;
         }
      }
      return null;
   }

   @Nullable
   private static PlayerTeam scoreboardTeam(Minecraft client) {
      ClientPacketListener handler = client.getConnection();
      if (handler == null) {
         return null;
      }

      PlayerInfo entry = handler.getPlayerInfo(client.player.getUUID());
      return entry == null ? null : entry.getTeam();
   }
}
