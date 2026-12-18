package dev.southside.module.impl.combat;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.RotationEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.utils.misc.Pair;
import dev.southside.utils.math.RayBoxIntersection;
import dev.southside.utils.types.Rotation;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.phys.Vec3;
import dev.southside.utils.network.PacketUtils;
import dev.southside.utils.player.AimRotationUtil;
import dev.southside.utils.rotation.MoveFixMode;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.raytrace.ClientRayTraceUtil;

public class AutoCrystal extends Module {
   public Slider range = new Slider("Range", 3.0, 1.0, 8.0, 0.01);

   public AutoCrystal() {
      super(Category.Combat, "AutoCrystal", "自动打水晶(无搜索/放置)");
   }

   @Override
   public int getRotationPriorityOffset() {
      return 500;
   }

   @Override
   public int rotationPriority() {
      return 2 + this.getRotationPriorityOffset();
   }

   @EventHandler(priority = 200)
   public void onUpdate(RotationEvent event) {
      if (Minecraft.getInstance() == null || Minecraft.getInstance().player == null || Minecraft.getInstance().level == null) {
         return;
      }
      for (Entity entity : minecraftClient.level.entitiesForRendering()) {
         if (entity instanceof EndCrystal) {
            Vec3 closestPoint = RayBoxIntersection.clampToBox(minecraftClient.player.getEyePosition(), entity.getBoundingBox());
            if (minecraftClient.player.getEyePosition().distanceTo(closestPoint) <= this.range.asDouble()) {
               Rotation aim = AimRotationUtil.toRotation(AimRotationUtil.findBestRotation(minecraftClient.player, entity, 1.0F));
               if (ClientRayTraceUtil.overBox(aim.yaw, aim.pitch, 3.0, entity.getBoundingBox())) {
                  Rotation rotation = RotationUtils.getRotationByVector(minecraftClient.player.getEyePosition(), closestPoint, false);
                  RotationUtils.rotationList.add(new Pair<>(rotation, this.rotationPriority()));
                  RotationUtils.strafeFixMode = MoveFixMode.Silent;
                  PacketUtils.sendPacketNoEvent(ServerboundInteractPacket.createAttackPacket(entity, minecraftClient.player.isShiftKeyDown()));
                  PacketUtils.sendPacketNoEvent(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
               }
               break;
            }
         }
      }
   }
}
