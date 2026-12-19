package dev.southside.module.impl.render;

import dev.southside.utils.render.Glass;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.event.events.RenderWorldOverlayEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.render.FrustumUtil;
import dev.southside.utils.render.WorldToScreen;
import dev.southside.utils.render.WorldToScreen.ScreenBounds;
import java.awt.Color;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class ESP2D extends Module {
   private static final int OUTLINE_COLOR = 0x96000000;
   private static final int BOX_COLOR = 0xFFFFFFFF;
   public final Switch players = new Switch("Players", true);
   public final Switch animals = new Switch("Animals", true);
   public final Switch mobs = new Switch("Mobs", false);
   public final Switch invisible = new Switch("Invisible", false);
   public final Switch passives = new Switch("Passives", true);
   public final Switch droppedItems = new Switch("Dropped Items", false);
   public final Switch healthBar = new Switch("Health Bar", true);
   public final Switch tags = new Switch("Tags", true);
   public final Switch filled = new Switch("Filled", true);
   public final Switch box = new Switch("Box", true);
   public final Dropdown boxMode = new Dropdown("BoxMode", "Box", "Box", "Corners");
   public final Slider tagSize = new Slider("Tag Size", 5.0, 1.0, 20.0, 0.1);
   public final Slider thickness = new Slider("Thickness", 1.5F, 0.25F, 5.0F, 0.25F);

   public ESP2D() {
      super(Category.Render, "ESP2D", "啥都视奸 (2D版本)");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      hideIf(boxMode.getLabel(), () -> !box.getValue());
      hideIf(tagSize.getLabel(), () -> !tags.getValue());
   }

   @EventHandler
   public void onRender(RenderWorldOverlayEvent event) {
      if (mc.player == null || mc.level == null) {
         return;
      }
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      renderer.setupAndDraw(true, context -> {
         WorldToScreen.Projection projection = new WorldToScreen.Projection();
         for (Entity entity : mc.level.entitiesForRendering()) {
            if (!shouldRenderEntity(entity) || !FrustumUtil.isEntityVisible(entity) || mc.player.distanceTo(entity) < 1.0F) {
               continue;
            }
            ScreenBounds bounds = projectEntity(projection, entity, event.getTickDelta());
            if (bounds == null) {
               continue;
            }
            if (healthBar.getValue() && entity instanceof LivingEntity living) {
               drawHealthBar(renderer, context, bounds, living);
            }
            if (tags.getValue()) {
               drawTag(renderer, context, bounds, entity);
            }
            if (filled.getValue()) {
               renderer.fillRectBoundsD(context, bounds.left(), bounds.top(), bounds.right(), bounds.bottom(), 0x78FFFFFF);
            }
            if (box.getValue()) {
               if (boxMode.isMode("Box")) {
                  drawBox(renderer, context, bounds);
               } else if (boxMode.isMode("Corners")) {
                  drawCorners(renderer, context, bounds);
               }
            }
         }
      });
   }

   private ScreenBounds projectEntity(WorldToScreen.Projection projection, Entity entity, float tickDelta) {
      Vec3 position = entity.getPosition(tickDelta);
      double halfWidth = entity.getBbWidth() / 1.5;
      double height = entity.getBbHeight() + (entity.isShiftKeyDown() ? -0.3 : 0.2) + 0.05;
      return projection.box(position.x, position.y, position.z, halfWidth, height);
   }

   private void drawHealthBar(NanoVGHelper renderer, long context, ScreenBounds bounds, LivingEntity entity) {
      double left = bounds.left();
      double top = bounds.top();
      double bottom = bounds.bottom();
      float ratio = entity.getMaxHealth() > 0.0F ? Mth.clamp(entity.getHealth() / entity.getMaxHealth(), 0.0F, 1.0F) : 0.0F;
      if (entity.getHealth() > 0.0F) {
         renderer.drawRectOutlineD(context, left - 4.0, top - 0.5, 2.0, bounds.height() + 0.5, 0.5, OUTLINE_COLOR);
         renderer.fillRectBoundsD(context, left - 4.0, top - 0.5, left - 2.0, bottom + 0.5, 0x46000000);
         int color = Color.HSBtoRGB(ratio / 3.0F, 1.0F, 0.8F) | 0xFF000000;
         renderer.fillRectBoundsD(context, left - 3.5, bottom - bounds.height() * ratio, left - 2.5, bottom, color);
      }
      if (bounds.height() - 0.5 > 50.0) {
         for (int mark = 1; mark < 10; mark++) {
            double y = bottom - 0.5 + (top - bottom + 0.5) / 10.0 * mark;
            renderer.fillRectBoundsD(context, left - 3.5, y, left - 2.5, y - 1.0, OUTLINE_COLOR);
         }
      }
   }

   private void drawTag(NanoVGHelper renderer, long context, ScreenBounds bounds, Entity entity) {
      String text = entity instanceof ItemEntity item ? item.getItem().getHoverName().getString() : entity.getDisplayName().getString();
      float size = tagSize.getValue().floatValue();
      float width = renderer.getTextWidth(context, text, size, Fonts.WQY);
      float x = (float)((bounds.left() + bounds.right()) / 2.0) - width / 2.0F;
      float y = (float)(bounds.top() - 10.0);
      Glass.control(context, x, y, width, renderer.getTextHeight(context, size, Fonts.WQY), 3.0F, Glass.Style.DARK, 1.0F);
      renderer.drawRawTextWithFormatting(context, text, x, y, BOX_COLOR, size, Fonts.WQY);
   }

   private void drawBox(NanoVGHelper renderer, long context, ScreenBounds bounds) {
      double left = bounds.left(), top = bounds.top(), right = bounds.right(), bottom = bounds.bottom();
      double lineWidth = thickness.getValue().doubleValue();
      renderer.fillRectBoundsD(context, left - 1.0, top, left + lineWidth, bottom + 0.5, OUTLINE_COLOR);
      renderer.fillRectBoundsD(context, left - 1.0, top - 0.5, right + 0.5, top + 0.5 + lineWidth, OUTLINE_COLOR);
      renderer.fillRectBoundsD(context, right - 0.5 - lineWidth, top, right + 0.5, bottom + 0.5, OUTLINE_COLOR);
      renderer.fillRectBoundsD(context, left - 1.0, bottom - lineWidth - 0.5, right + 0.5, bottom + 0.5, OUTLINE_COLOR);
      renderer.fillRectBoundsD(context, left - 0.5, top, left + lineWidth - 0.5, bottom, BOX_COLOR);
      renderer.fillRectBoundsD(context, left, bottom - lineWidth, right, bottom, BOX_COLOR);
      renderer.fillRectBoundsD(context, left - 0.5, top, right, top + lineWidth, BOX_COLOR);
      renderer.fillRectBoundsD(context, right - lineWidth, top, right, bottom, BOX_COLOR);
   }

   private void drawCorners(NanoVGHelper renderer, long context, ScreenBounds bounds) {
      double left = bounds.left(), top = bounds.top(), right = bounds.right(), bottom = bounds.bottom();
      double horizontalLength = (right - left) / 3.0;
      double verticalLength = bounds.height() / 4.0;
      renderer.fillRectBoundsD(context, left + 0.5, top, left - 1.0, top + verticalLength + 0.5, OUTLINE_COLOR);
      renderer.fillRectBoundsD(context, left - 1.0, bottom, left + 0.5, bottom - verticalLength - 0.5, OUTLINE_COLOR);
      renderer.fillRectBoundsD(context, left - 1.0, top - 0.5, left + horizontalLength + 0.5, top + 1.0, OUTLINE_COLOR);
      renderer.fillRectBoundsD(context, right - horizontalLength - 0.5, top - 0.5, right, top + 1.0, OUTLINE_COLOR);
      renderer.fillRectBoundsD(context, right - 1.0, top, right + 0.5, top + verticalLength + 0.5, OUTLINE_COLOR);
      renderer.fillRectBoundsD(context, right - 1.0, bottom, right + 0.5, bottom - verticalLength - 0.5, OUTLINE_COLOR);
      renderer.fillRectBoundsD(context, left - 1.0, bottom - 1.0, left + horizontalLength + 0.5, bottom + 0.5, OUTLINE_COLOR);
      renderer.fillRectBoundsD(context, right - horizontalLength - 0.5, bottom - 1.0, right + 0.5, bottom + 0.5, OUTLINE_COLOR);
      renderer.fillRectBoundsD(context, left, top, left - 0.5, top + verticalLength, BOX_COLOR);
      renderer.fillRectBoundsD(context, left, bottom, left - 0.5, bottom - verticalLength, BOX_COLOR);
      renderer.fillRectBoundsD(context, left - 0.5, top, left + horizontalLength, top + 0.5, BOX_COLOR);
      renderer.fillRectBoundsD(context, right - horizontalLength, top, right, top + 0.5, BOX_COLOR);
      renderer.fillRectBoundsD(context, right - 0.5, top, right, top + verticalLength, BOX_COLOR);
      renderer.fillRectBoundsD(context, right - 0.5, bottom, right, bottom - verticalLength, BOX_COLOR);
      renderer.fillRectBoundsD(context, left, bottom - 0.5, left + horizontalLength, bottom, BOX_COLOR);
      renderer.fillRectBoundsD(context, right - horizontalLength, bottom - 0.5, right - 0.5, bottom, BOX_COLOR);
   }

   private boolean shouldRenderEntity(Entity entity) {
      if (!(entity instanceof LivingEntity living)) {
         return droppedItems.getValue() && entity instanceof ItemEntity;
      }
      boolean matchingType = players.getValue() && living instanceof Player
         || mobs.getValue() && (living instanceof Mob || living instanceof Slime)
         || passives.getValue() && (living instanceof Villager || living instanceof AbstractGolem)
         || animals.getValue() && living instanceof Animal;
      return matchingType && entity.isAlive() && (!entity.isInvisible() || invisible.getValue());
   }
}
