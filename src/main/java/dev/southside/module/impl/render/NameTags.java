package dev.southside.module.impl.render;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Font;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.Southside;
import dev.southside.event.events.RenderWorldOverlayEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.misc.AntiBot;
import dev.southside.module.impl.misc.GodItemDetector;
import dev.southside.module.impl.misc.HackerDetector;
import dev.southside.module.impl.misc.MurderFinder;
import dev.southside.module.impl.misc.Teams;
import dev.southside.orbit.EventHandler;
import dev.southside.player.FakePlayerEntity;
import dev.southside.player.FriendManager;
import dev.southside.utils.combat.TargetFilter;
import dev.southside.utils.render.WorldToScreen;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.nanovg.NanoVG;

public class NameTags extends Module {
   private static final Color PANEL_BACKGROUND = new Color(34, 35, 38, 191);
   private static final Color SUMMER_BACKGROUND = new Color(0, 0, 0, 76);
   private static final float PANEL_TOP = -62.5F;
   private static final float PANEL_HEIGHT = 52.5F;
   private static final float CORNER_RADIUS = 7.5F;

   public final Dropdown style = new Dropdown("Style", new String[]{"Classic", "Summer", "Retro", "Simple"}, "Choose nametag style", 2, 0);
   public final Switch distanceScale = new Switch("Distance Scale", false);
   public final Switch showGodItem = new Switch("Show GodItem", true);
   public final Switch showMurder = new Switch("Show Murder", true);
   public final Switch hideVanillaName = new Switch("Hide Vanilla Name", true);
   public final Switch hideMe = new Switch("Hide Me", true);
   public final Switch customScale = new Switch("Custom Scale", false);
   public final Switch backgroundGlow = new Switch("Background Glow", false);
   public final Slider scale = new Slider("Scale", 1.0F, 0.1F, 10.0F, 0.1F);

   // Reused in draw order; no slot holds an entity or world between frames.
   private final transient List<Tag> tags = new ArrayList<>();

   public NameTags() {
      super(Category.Render, "NameTags", "视奸。。。");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      hideIf(customScale.getLabel(), distanceScale::getValue);
      hideIf(scale.getLabel(), () -> !customScale.getValue() || distanceScale.getValue());
   }

   @EventHandler
   public void onRender(RenderWorldOverlayEvent event) {
      if (mc.level == null) return;
      String mode = style.getMode();
      boolean compact = mode.equals("Simple") || mode.equals("Summer");
      boolean byDistance = !customScale.getValue() && distanceScale.getValue();
      float fixedScale = customScale.getValue() ? (float)scale.getDouble() : 1.0F;
      Locale locale = Locale.getDefault(Locale.Category.FORMAT);
      WorldToScreen.Projection projection = null;
      int count = 0;
      for (Entity entity : mc.level.entitiesForRendering()) {
         if (!(entity instanceof LivingEntity living) || !isDisplayedType(entity)
            || entity == mc.player && (hideMe.getValue() || mc.options.getCameraType().isFirstPerson())) continue;
         if (projection == null) projection = new WorldToScreen.Projection();
         Vec3 position = entity.getPosition(event.getTickDelta());
         double height = entity.getBbHeight() + (entity.isShiftKeyDown() ? -0.3 : 0.2) + 0.05;
         var bounds = projection.box(position.x, position.y, position.z, (entity.getBbWidth() + 0.2) / 2.0, height);
         if (bounds == null) continue;
         Vec2 anchor = bounds.labelAnchor();
         double distance = compact || byDistance ? mc.gameRenderer.getMainCamera().position().distanceTo(position) : 0.0;
         float factor = byDistance ? (float)Math.max(1.0 - distance * 0.01, 0.5) : fixedScale;
         // Retro text is clipped to the panel. Include glow and antialiasing in its extent.
         if (mode.equals("Retro") && (anchor.y + (PANEL_TOP + PANEL_HEIGHT + 12) * factor < -1
            || anchor.y + (PANEL_TOP - 12) * factor > mc.getWindow().getGuiScaledHeight() + 1)) continue;
         if (count == tags.size()) tags.add(new Tag());
         Tag tag = tags.get(count++);
         tag.anchor = anchor;
         tag.scale = factor;
         tag.name = displayName(living);
         tag.updateVitals(living.getHealth(), living.getMaxHealth(), distance, compact, locale);
      }
      if (tags.size() > count) tags.subList(count, tags.size()).clear();
      if (count != 0) {
         NanoVGHelper.INSTANCE.setupAndDraw(true, vg -> {
            int guiScale = mc.getWindow().getGuiScale();
            for (Tag tag : tags) drawNameTag(vg, tag, mode, guiScale);
         });
      }
   }

   @Override
   public void onDisable() {
      tags.clear();
   }

   private static boolean isDisplayedType(Entity entity) {
      return !(entity instanceof FakePlayerEntity) && TargetFilter.isTargetTypeEnabled(entity);
   }

   private String displayName(LivingEntity entity) {
      String name;
      boolean friend = false;
      boolean teammate = false;
      if (entity instanceof Player player) {
         if (player.getGameProfile() != null) {
            name = player.getGameProfile().name();
            FriendManager friends = Southside.INSTANCE.getFriendManager();
            friend = friends != null && friends.friends.contains(name);
         } else {
            name = entity.getDisplayName().getString();
         }
         teammate = Teams.isTeammate(player);
      } else {
         name = entity.getDisplayName().getString();
      }
      boolean bot = AntiBot.isBot(entity);
      boolean hacker = Southside.INSTANCE.getModuleManager().getModuleByClass(HackerDetector.class).isFlaggedHacker(entity);

      name = addGodItemTags(entity, name);
      if (showMurder.getValue() && MurderFinder.isMurderer(entity)) {
         name = prependTag(name, "Murder", ChatFormatting.DARK_RED);
      }
      if (teammate) {
         name = prependTag(name, "Team", ChatFormatting.GREEN);
      }
      if (friend) {
         name = prependTag(name, "Friend", ChatFormatting.GREEN);
      }
      if (bot) {
         name = prependTag(name, "Bot", ChatFormatting.RED);
      }
      if (hacker) {
         name = prependTag(name, "Hacker", ChatFormatting.DARK_RED);
      }
      return name;
   }

   private String addGodItemTags(LivingEntity entity, String name) {
      GodItemDetector detector = GodItemDetector.getInstance();
      if (!showGodItem.getValue() || detector == null || !detector.isEnabled()) {
         return name;
      }
      GodItemDetector.GodItemTagMode mode = GodItemDetector.GodItemTagMode.values()[detector.godItemTags.getValue()];
      if (mode != GodItemDetector.GodItemTagMode.BOTH && mode != GodItemDetector.GodItemTagMode.NAMETAG) {
         return name;
      }
      if (GodItemDetector.godAxeEntities.contains(entity)) {
         name = prependTag(name, "GodAxe", ChatFormatting.GOLD);
      }
      if (GodItemDetector.endCrystalEntities.contains(entity)) {
         name = prependTag(name, "Crystal", ChatFormatting.DARK_PURPLE);
      }
      if (GodItemDetector.godAppleEntities.contains(entity)) {
         name = prependTag(name, "GApple", ChatFormatting.LIGHT_PURPLE);
      }
      if (GodItemDetector.maceEntities.contains(entity)) {
         name = prependTag(name, "Mace", ChatFormatting.YELLOW);
      }
      return name;
   }

   private static String prependTag(String name, String tag, ChatFormatting color) {
      return color + "[" + tag + "] " + ChatFormatting.RESET + name;
   }

   private void drawNameTag(long context, Tag tag, String mode, int guiScale) {
      NanoVG.nvgSave(context);
      try {
         NanoVG.nvgTranslate(context, tag.anchor.x, tag.anchor.y);
         if (tag.scale != 1.0F) NanoVG.nvgScale(context, tag.scale, tag.scale);
         tag.prepareMetrics(context, guiScale, mode);
         switch (mode) {
            case "Classic", "Retro" -> drawHealthPanel(context, tag, mode.equals("Retro"));
            case "Summer", "Simple" -> drawCompactPanel(context, tag, mode.equals("Summer"));
         }
      } finally {
         NanoVG.nvgRestore(context);
      }
   }

   private void drawHealthPanel(long context, Tag tag, boolean retro) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      String name = tag.name, health = tag.health;
      float width = retro ? Math.max(tag.nameWidth.measure(context, name, 18.0F, Fonts.SEMIBOLD),
         tag.healthWidth.measure(context, health, 12.0F, Fonts.REGULAR)) + 18.0F : 197.5F;
      if (retro) {
         float extent = (width * 0.5F + 12.0F) * tag.scale + 1.0F;
         if (tag.anchor.x + extent < 0 || tag.anchor.x - extent > mc.getWindow().getGuiScaledWidth()) return;
      }
      float left = -width / 2.0F;
      float healthWidth = width * tag.ratio;
      float lineHeight = tag.lineHeight;
      float textY = PANEL_TOP + (((retro ? 60.0F : 52.5F) - 30.0F) / 2.0F + lineHeight / 2.0F);
      if (backgroundGlow.getValue()) {
         renderer.drawDropShadow(context, left, PANEL_TOP, width, PANEL_HEIGHT,
            10.0F, 0.0F, CORNER_RADIUS, PANEL_BACKGROUND);
      }

      if (retro) {
         if (healthWidth < width) {
            drawClippedRetro(context, left + healthWidth, width - healthWidth, left, width, textY, lineHeight,
               name, health, PANEL_BACKGROUND.getRGB(), Color.WHITE.getRGB());
         }
         if (healthWidth > 0.0F) {
            drawClippedRetro(context, left, healthWidth, left, width, textY, lineHeight,
               name, health, 0x7FFFFFFF, Color.BLACK.getRGB());
         }
      } else {
         renderer.drawRoundedRect(context, left, PANEL_TOP, width, PANEL_HEIGHT, PANEL_BACKGROUND.getRGB(), CORNER_RADIUS);
         if (healthWidth > 0.0F) {
            NanoVG.nvgSave(context);
            try {
               NanoVG.nvgIntersectScissor(context, left, -14.0F, healthWidth, 4.0F);
               renderer.drawRoundedRectVaried(context, left, PANEL_TOP, width, PANEL_HEIGHT,
                  Color.WHITE.getRGB(), 0.0F, 0.0F, CORNER_RADIUS, CORNER_RADIUS);
            } finally {
               NanoVG.nvgRestore(context);
            }
         }
         renderer.drawTextWithFormatting(context, name, left + 9.0F, textY, Color.WHITE.getRGB(), 13.0F, Fonts.SEMIBOLD);
         renderer.drawTextWithFormatting(context, health, left + 9.0F, textY + lineHeight + 4.5F, Color.WHITE.getRGB(), 8.0F, Fonts.REGULAR);
      }
   }

   private static void drawClippedRetro(long vg, float clipX, float clipWidth, float left, float width,
                                        float textY, float lineHeight, String name, String health, int background, int text) {
      NanoVG.nvgSave(vg);
      try {
         NanoVG.nvgIntersectScissor(vg, clipX, PANEL_TOP, clipWidth, PANEL_HEIGHT);
         NanoVGHelper renderer = NanoVGHelper.INSTANCE;
         renderer.drawRoundedRect(vg, left, PANEL_TOP, width, PANEL_HEIGHT, background, CORNER_RADIUS);
         renderer.drawTextWithFormatting(vg, name, left + 9.0F, textY, text, 18.0F, Fonts.SEMIBOLD);
         renderer.drawTextWithFormatting(vg, health, left + 9.0F, textY + lineHeight + 4.5F, text, 12.0F, Fonts.REGULAR);
      } finally {
         NanoVG.nvgRestore(vg);
      }
   }

   private void drawCompactPanel(long context, Tag tag, boolean summer) {
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      String name = tag.name, health = tag.health, range = tag.range;
      float lineHeight = tag.lineHeight;
      float nameWidth = tag.nameWidth.measure(context, name, 13.0F, Fonts.SEMIBOLD);
      float healthWidth = tag.healthWidth.measure(context, health, 13.0F, Fonts.SEMIBOLD);
      float rangeWidth = tag.rangeWidth.measure(context, range, 13.0F, Fonts.SEMIBOLD);
      float width = nameWidth + healthWidth + rangeWidth + 20.0F;
      float height = lineHeight + 20.0F;
      float left = -width / 2.0F;
      float top = -height / 2.0F;
      if (summer) {
         if (backgroundGlow.getValue()) {
            renderer.drawDropShadow(context, left, top, width, height, 10.0F, 0.0F, CORNER_RADIUS, SUMMER_BACKGROUND);
         }
         renderer.drawRoundedRect(context, left, top, width, height, SUMMER_BACKGROUND.getRGB(), CORNER_RADIUS);
      } else {
         renderer.drawRect(context, left, top, width, height, 0xB4000000);
      }
      float textY = top + 10.0F + lineHeight / 2.0F;
      float textX = left + 10.0F;
      renderer.drawTextWithFormatting(context, name, textX, textY, Color.WHITE.getRGB(), 13.0F, Fonts.SEMIBOLD);
      textX += nameWidth;
      renderer.drawTextWithFormatting(context, health, textX, textY, Color.WHITE.getRGB(), 13.0F, Fonts.SEMIBOLD);
      textX += healthWidth;
      renderer.drawTextWithFormatting(context, range, textX, textY, summer ? 0xFF808080 : 0xFFB4B4B4, 13.0F, Fonts.SEMIBOLD);
      if (!summer) {
         renderer.drawRect(context, left, top + height, width, 2.0F, 0x1EFFFFFF);
         renderer.drawRect(context, left, top + height, width * tag.ratio, 2.0F, 0xDCFFFFFF);
      }
   }

   private static final class Tag {
      Vec2 anchor;
      float scale, ratio, lineHeight;
      String name, health, range;
      private float lastHp, lastMaxHp, measuredScale;
      private double lastDistance;
      private boolean wasCompact;
      private Locale locale;
      private long measuredContext;
      private int measuredGuiScale;
      private String measuredMode;
      final Width nameWidth = new Width(), healthWidth = new Width(), rangeWidth = new Width();

      void updateVitals(float hp, float maxHp, double distance, boolean compact, Locale current) {
         boolean changed = !current.equals(locale) || wasCompact != compact;
         if (changed || hp != lastHp || maxHp != lastMaxHp) {
            health = compact ? " " + (int)hp + "HP" : String.format(current, "Health: %.1f / %.1f", hp, maxHp);
            lastHp = hp;
            lastMaxHp = maxHp;
         }
         if (compact && (changed || distance != lastDistance)) {
            range = String.format(current, " %.1fm", distance);
            lastDistance = distance;
         }
         locale = current;
         wasCompact = compact;
         ratio = Mth.clamp(hp / maxHp, 0.0F, 1.0F);
      }

      void prepareMetrics(long vg, int guiScale, String mode) {
         if (vg == measuredContext && guiScale == measuredGuiScale && scale == measuredScale && mode.equals(measuredMode)) return;
         nameWidth.text = healthWidth.text = rangeWidth.text = null;
         boolean compact = mode.equals("Simple") || mode.equals("Summer");
         lineHeight = NanoVGHelper.INSTANCE.getTextHeight(vg, compact ? 13.0F : 12.0F, compact ? Fonts.SEMIBOLD : Fonts.REGULAR);
         measuredContext = vg;
         measuredGuiScale = guiScale;
         measuredScale = scale;
         measuredMode = mode;
      }
   }

   private static final class Width {
      String text;
      float width;
      float measure(long vg, String value, float size, Font font) {
         if (!value.equals(text)) {
            width = NanoVGHelper.INSTANCE.getTextWidth(vg, value, size, font);
            text = value;
         }
         return width;
      }
   }
}
