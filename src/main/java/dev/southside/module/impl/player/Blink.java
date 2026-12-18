package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.event.PacketDirection;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.player.FakePlayerEntity;
import dev.southside.utils.network.PacketUtils;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

public class Blink extends Module {
   public final Slider maxPackets = new Slider("Max Packets", 1, 1, 200, 1);
   public static final Switch slowRelease = new Switch("Slow Release", false);
   public final Switch ignoreKeepAlive = new Switch("Ignore KeepAlive", false);
   public final Switch antiAim = new Switch("Anti Aim", true);
   public final Switch arrow = new Switch("Arrow", true);
   public final Switch projectile = new Switch("Projectile", true);
   public final Switch tnt = new Switch("TNT", true);
   public final Switch player = new Switch("Player", true);

   private final LinkedList<List<Packet<?>>> packetGroups = new LinkedList<>();
   private final List<Vec3> positionHistory = new ArrayList<>();
   private FakePlayerEntity fakePlayer;
   private int bufferedTicks;

   public Blink() {
      super(Category.Player, "Blink", "666开瞬移了。。");
   }

   @Override
   public void onEnable() {
      if (mc.player == null || mc.level == null) {
         setEnabled(false);
         return;
      }
      packetGroups.clear();
      packetGroups.add(new ArrayList<>());
      mc.player.getAbilities().mayBuild = true;
      mc.player.onGameModeChanged(GameType.SURVIVAL);
      fakePlayer = new FakePlayerEntity(mc.player, mc.player.getGameProfile().name(), 20.0F, true);
      fakePlayer.spawned = true;
      fakePlayer.targeted = true;
      fakePlayer.spawn();
      bufferedTicks = 0;
      positionHistory.add(mc.player.position());
      super.onEnable();
   }

   @Override
   public void onDisable() {
      while (!packetGroups.isEmpty()) {
         releaseOldestGroup();
      }
      positionHistory.clear();
      bufferedTicks = 0;
      if (fakePlayer != null) {
         if (mc.level != null) {
            mc.level.removeEntity(fakePlayer.getId(), RemovalReason.DISCARDED);
         }
         fakePlayer = null;
      }
      super.onDisable();
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (event.getDirection() != PacketDirection.SEND
         || ignoreKeepAlive.getValue() && event.getPacket() instanceof ServerboundKeepAlivePacket) {
         return;
      }
      if (packetGroups.isEmpty()) {
         packetGroups.add(new ArrayList<>());
      }
      packetGroups.getLast().add(event.getPacket());
      event.setCancelled(true);
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (mc.player == null || mc.level == null) {
         setEnabled(false);
         return;
      }
      bufferedTicks++;
      packetGroups.add(new ArrayList<>());
      positionHistory.add(mc.player.position());
      if (packetGroups.size() >= maxPackets.getValue().intValue() || bufferedTicks % 10 == 0 && slowRelease.getValue()) {
         releaseOldestGroup();
      }
      if (antiAim.getValue()) {
         while (packetGroups.size() >= 3 && hasNearbyThreat()) {
            releaseOldestGroup();
         }
      }
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      setEnabled(false);
   }

   private void releaseOldestGroup() {
      if (packetGroups.isEmpty()) {
         return;
      }
      for (Packet<?> packet : packetGroups.removeFirst()) {
         PacketUtils.sendPacketNoEvent(packet);
         updateFakePlayer(packet);
      }
      if (!positionHistory.isEmpty()) {
         positionHistory.removeFirst();
      }
   }

   private boolean hasNearbyThreat() {
      if (positionHistory.isEmpty()) {
         return false;
      }
      for (Entity entity : mc.level.entitiesForRendering()) {
         if (isTrackedThreat(entity) && threatensBufferedPosition(entity)) {
            return true;
         }
      }
      return false;
   }

   private boolean isTrackedThreat(Entity entity) {
      return arrow.getValue() && entity instanceof Arrow arrowEntity && !arrowEntity.isInGround()
         || projectile.getValue() && (entity instanceof Snowball || entity instanceof ThrownEgg)
         || tnt.getValue() && entity instanceof PrimedTnt
         || player.getValue() && entity instanceof Player && fakePlayer != null
            && entity.getId() != fakePlayer.getId() && entity.getId() != mc.player.getId();
   }

   private boolean threatensBufferedPosition(Entity entity) {
      if (entity instanceof Projectile flyingEntity) {
         return projectileIntersectsHistory(flyingEntity);
      }
      Vec3 serverPosition = positionHistory.getFirst();
      if (entity instanceof PrimedTnt explosive) {
         return explosive.distanceToSqr(serverPosition) <= 30.0 && explosive.getFuse() <= 10;
      }
      return entity instanceof Player otherPlayer && otherPlayer.distanceToSqr(serverPosition) <= 25.0
         && !otherPlayer.getUUID().equals(mc.player.getUUID());
   }

   private boolean projectileIntersectsHistory(Projectile entity) {
      double collisionRadius = 1.2F;
      double gravity = 0.05F;
      if (!(entity instanceof Arrow) && (entity instanceof Snowball || entity instanceof ThrownEgg)) {
         collisionRadius = 0.25F;
         gravity = 1.2F;
      }
      double x = entity.getX();
      double y = entity.getY();
      double z = entity.getZ();
      double velocityX = entity.getDeltaMovement().x;
      double velocityY = entity.getDeltaMovement().y;
      double velocityZ = entity.getDeltaMovement().z;
      int historyIndex = 0;
      int projectedHistorySize = positionHistory.size();
      for (int tick = 0; y > -60.0 && tick < positionHistory.size() && historyIndex < positionHistory.size(); tick++) {
         Vec3 start = new Vec3(x, y, z);
         Vec3 end = new Vec3(x + velocityX, y + velocityY, z + velocityZ);
         BlockHitResult hit = mc.level.clip(new ClipContext(start, end, Block.COLLIDER, Fluid.NONE, mc.player));
         if (hit != null && hit.getType() == Type.BLOCK) {
            return false;
         }
         AABB projectileBounds = new AABB(x - collisionRadius, y - collisionRadius, z - collisionRadius,
            x + collisionRadius, y + collisionRadius, z + collisionRadius);
         Vec3 bufferedPosition = positionHistory.get(historyIndex);
         float playerHeight = 2.2F;
         float playerHalfWidth = 0.6F;
         AABB playerBounds = new AABB(
            bufferedPosition.x - playerHalfWidth, bufferedPosition.y - playerHeight / 2.0F, bufferedPosition.z - playerHalfWidth,
            bufferedPosition.x + playerHalfWidth, bufferedPosition.y + playerHeight, bufferedPosition.z + playerHalfWidth);
         if (projectileBounds.intersects(playerBounds)) {
            return true;
         }
         x += velocityX;
         y += velocityY;
         z += velocityZ;
         BlockPos position = new BlockPos((int)x, (int)y, (int)z);
         double drag = mc.level.getBlockState(position).getBlock().defaultBlockState().liquid() ? 0.6 : (double)0.99F;
         velocityX *= drag;
         velocityY *= drag;
         velocityZ *= drag;
         velocityY -= gravity;
         projectedHistorySize++;
         historyIndex += releaseStep(tick + 1, projectedHistorySize - historyIndex);
      }
      return false;
   }

   private static int releaseStep(int tick, int queuedPositions) {
      return queuedPositions >= 195 || slowRelease.getValue() && tick % 10 == 0 ? 1 : 0;
   }

   private void updateFakePlayer(Packet<?> packet) {
      if (fakePlayer == null) {
         return;
      }
      if (packet instanceof Pos movement) {
         fakePlayer.setPos(movement.x, movement.y, movement.z);
         fakePlayer.setOnGround(movement.isOnGround());
      } else if (packet instanceof Rot look) {
         fakePlayer.setYHeadRot(look.getYRot(fakePlayer.getYRot()));
         fakePlayer.setYRot(look.getYRot(fakePlayer.getYRot()));
         fakePlayer.setXRot(look.xRot);
         fakePlayer.setOnGround(look.isOnGround());
      } else if (packet instanceof PosRot movement) {
         fakePlayer.setPos(movement.x, movement.y, movement.z);
         fakePlayer.setYRot(movement.yRot);
         fakePlayer.setYHeadRot(movement.getYRot(fakePlayer.getYRot()));
         fakePlayer.setXRot(movement.xRot);
         fakePlayer.setOnGround(movement.isOnGround());
      } else if (packet instanceof net.minecraft.network.protocol.game.ServerboundPlayerInputPacket input) {
         fakePlayer.setShiftKeyDown(input.input().shift());
      } else if (packet instanceof ServerboundPlayerCommandPacket command) {
         switch (command.getAction()) {
            case START_SPRINTING -> fakePlayer.setSprinting(true);
            case STOP_SPRINTING -> fakePlayer.setSprinting(false);
            default -> { }
         }
      } else if (packet instanceof ServerboundSwingPacket swing) {
         fakePlayer.swing(swing.getHand());
      }
   }
}
