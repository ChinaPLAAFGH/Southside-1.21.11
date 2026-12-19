package dev.southside.module.impl.render;

import dev.southside.utils.render.Glass;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Font;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.Southside;
import dev.southside.event.events.RenderWorldOverlayEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.client.Targets;
import dev.southside.module.impl.misc.GodItemDetector;
import dev.southside.module.impl.misc.HackerDetector;
import dev.southside.orbit.EventHandler;
import dev.southside.player.FakePlayerEntity;
import dev.southside.render.nanovg.NanoVgPainter;
import dev.southside.utils.EnchantmentUtil;
import dev.southside.utils.render.WorldToScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public class Detector extends Module {
   private static final List<EquipmentSlot> ARMOR_SLOTS = List.of(
      EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
   private static final Font FONT = Fonts.REGULAR;
   private static final Map<Holder<MobEffect>, String> EFFECT_NAMES = Map.of(
      MobEffects.SPEED, "Spd", MobEffects.STRENGTH, "Str", MobEffects.RESISTANCE, "Res",
      MobEffects.REGENERATION, "Reg", MobEffects.FIRE_RESISTANCE, "FRes",
      MobEffects.ABSORPTION, "Abs", MobEffects.INVISIBILITY, "Inv",
      MobEffects.JUMP_BOOST, "Jump", MobEffects.SLOWNESS, "Slow", MobEffects.WEAKNESS, "Weak");
   public final Switch distanceScale = new Switch("Distance Scale", false);
   public final Switch customScale = new Switch("Custom Scale", false);
   public final Slider scale = new Slider("Scale", 1.0F, 0.1F, 10.0F, 0.1F);
   public final Switch respectTargets = new Switch("Respect Targets", true);
   public final Switch showDistance = new Switch("Show Distance", true);
   public final Switch showProtection = new Switch("Show Protection", true);
   public final Switch showPotions = new Switch("Show Potions", true);
   public final Slider range = new Slider("Range", 40.0, 5.0, 120.0, 1.0);
   public final Slider offsetY = new Slider("Offset Y", 0.0, -60.0, 120.0, 1.0);

   public Detector() {
      super(Category.Render, "Detector", "在玩家脚底显示状态监控");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      hideIf(customScale.getLabel(), distanceScale::getValue);
      hideIf(scale.getLabel(), () -> !customScale.getValue() || distanceScale.getValue());
   }

   @EventHandler
   public void onRender(RenderWorldOverlayEvent event) {
      if (mc.player == null || mc.level == null) {
         return;
      }
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      renderer.setupAndDraw(true, context -> {
         for (Player player : mc.level.players()) {
            if (shouldDisplay(player) && mc.player.distanceTo(player) <= range.getValue().floatValue()) {
               drawPlayerInfo(renderer, context, player, event.getTickDelta());
            }
         }
      });
   }

   private boolean shouldDisplay(Player player) {
      return player != mc.player && player.isAlive() && !player.isSpectator()
         && (!respectTargets.getValue() || !(player instanceof FakePlayerEntity) && Targets.targets.players.getValue());
   }

   private void drawPlayerInfo(NanoVGHelper renderer, long context, Player player, float tickDelta) {
      Vec3 feet = player.getPosition(tickDelta).add(0.0, 0.05, 0.0);
      Vec2 screen = WorldToScreen.getBoxScreenCenter(feet.x, feet.y, feet.z, 0.0, 0.0);
      if (screen == null) {
         return;
      }
      List<String> lines = buildInfoLines(player);
      if (lines.isEmpty()) {
         return;
      }
      float fontSize = 11.0F;
      float lineSpacing = renderer.getTextHeight(context, fontSize, FONT) + 2.0F;
      float textWidth = 0.0F;
      for (String line : lines) {
         textWidth = Math.max(textWidth, renderer.getTextWidth(context, line, fontSize, FONT));
      }
      float width = textWidth + 18.0F;
      float height = lineSpacing * lines.size() + 12.0F;
      float left = screen.x - width / 2.0F;
      float top = screen.y + offsetY.getValue().floatValue() - height;
      double distance = mc.gameRenderer.getMainCamera().position().distanceTo(player.getPosition(tickDelta));
      float renderScale = customScale.getValue() ? (float)scale.asDouble()
         : distanceScale.getValue() ? (float)Math.max(0.5, 1.0 - distance * 0.01) : 1.0F;
      NanoVgPainter.scale(screen.x, screen.y, renderScale);
      try {
         Glass.panel(context, left, top, width, height, 7.5F, Glass.Style.DARK, 1.0F, 6.0F);
         float y = top + 8.0F;
         for (String line : lines) {
            renderer.drawRawTextWithFormatting(context, line, left + 9.0F, y, -1, fontSize, FONT);
            y += lineSpacing;
         }
      } finally {
         NanoVgPainter.restore();
      }
   }

   private List<String> buildInfoLines(Player player) {
      List<String> lines = new ArrayList<>();
      List<String> threats = getThreatTags(player);
      if (!threats.isEmpty()) {
         lines.add(String.join(" ", threats));
      }
      if (showDistance.getValue()) {
         lines.add(ChatFormatting.GRAY + "Dist " + ChatFormatting.WHITE + String.format("%.1fm", mc.player.distanceTo(player)));
      }
      if (showProtection.getValue()) {
         lines.add(formatProtection(player));
         int sharpness = EnchantmentUtil.getLevel(Enchantments.SHARPNESS, player.getMainHandItem());
         if (!player.getMainHandItem().isEmpty() && sharpness > 0) {
            ChatFormatting color = sharpness >= 5 ? ChatFormatting.RED : sharpness >= 3 ? ChatFormatting.YELLOW : ChatFormatting.WHITE;
            lines.add(ChatFormatting.GRAY + "Sharp " + color + sharpness);
         }
      }
      if (showPotions.getValue() && !player.getActiveEffects().isEmpty()) {
         List<String> effects = new ArrayList<>();
         for (MobEffectInstance effect : player.getActiveEffects()) {
            String name = EFFECT_NAMES.get(effect.getEffect());
            if (name == null) {
               String fullName = effect.getEffect().value().getDisplayName().getString();
               name = fullName.length() > 4 ? fullName.substring(0, 3) : fullName;
            }
            int level = effect.getAmplifier() + 1;
            effects.add(level > 1 ? name + level : name);
         }
         lines.add(ChatFormatting.AQUA + String.join(" ", effects));
      }
      return lines;
   }

   private String formatProtection(Player player) {
      boolean hasArmor = false;
      int maximumLevel = 0;
      for (EquipmentSlot slot : ARMOR_SLOTS) {
         ItemStack armor = player.getItemBySlot(slot);
         if (!armor.isEmpty()) {
            hasArmor = true;
            maximumLevel = Math.max(maximumLevel, EnchantmentUtil.getLevel(Enchantments.PROTECTION, armor));
         }
      }
      if (!hasArmor) {
         return ChatFormatting.GRAY + "Prot " + ChatFormatting.RED + "None";
      }
      ChatFormatting color = maximumLevel >= 4 ? ChatFormatting.RED : maximumLevel >= 2 ? ChatFormatting.YELLOW : ChatFormatting.GREEN;
      return ChatFormatting.GRAY + "Prot " + color + maximumLevel;
   }

   private List<String> getThreatTags(Player player) {
      List<String> tags = new ArrayList<>();
      HackerDetector hackerDetector = Southside.INSTANCE.getModuleManager().getModuleByClass(HackerDetector.class);
      if (hackerDetector.isEnabled() && hackerDetector.isFlaggedHacker(player)) {
         tags.add(ChatFormatting.DARK_RED + "[Hacker]" + ChatFormatting.RESET);
      }
      GodItemDetector detector = GodItemDetector.getInstance();
      if (detector == null || !detector.isEnabled()) {
         return tags;
      }
      GodItemDetector.GodItemTagMode mode = GodItemDetector.GodItemTagMode.values()[detector.godItemTags.getValue()];
      if (mode != GodItemDetector.GodItemTagMode.BOTH && mode != GodItemDetector.GodItemTagMode.DETECTOR) {
         return tags;
      }
      if (GodItemDetector.godAxeEntities.contains(player)) {
         tags.add(ChatFormatting.GOLD + "[GodAxe]" + ChatFormatting.RESET);
      }
      if (GodItemDetector.maceEntities.contains(player)) {
         tags.add(ChatFormatting.YELLOW + "[Mace]" + ChatFormatting.RESET);
      }
      if (GodItemDetector.endCrystalEntities.contains(player)) {
         tags.add(ChatFormatting.DARK_PURPLE + "[Crystal]" + ChatFormatting.RESET);
      }
      if (GodItemDetector.godAppleEntities.contains(player)) {
         tags.add(ChatFormatting.LIGHT_PURPLE + "[GApple]" + ChatFormatting.RESET);
      }
      return tags;
   }
}
