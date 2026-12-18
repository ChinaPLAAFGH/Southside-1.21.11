package dev.southside.mixin.entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.authlib.GameProfile;
import dev.southside.Southside;
import dev.southside.event.Stage;
import dev.southside.event.events.MotionEvent;
import dev.southside.event.events.PlayerMoveEvent;
import dev.southside.event.events.PlayerTickEvent;
import dev.southside.event.events.SprintPacketEvent;
import dev.southside.event.events.PlayerSlowdownEvent;
import dev.southside.module.impl.misc.Disabler;
import dev.southside.utils.network.PacketUtils;
import dev.southside.utils.player.PlayerUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.StatusOnly;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LocalPlayer.class})
public abstract class MixinClientPlayerEntity extends Player {
   @Shadow
   public int positionReminder;
   @Shadow
   public double xLast;
   @Shadow
   public double yLast;
   @Shadow
   public double zLast;
   @Shadow
   public float yRotLast;
   @Shadow
   public float xRotLast;
   @Shadow
   public boolean lastOnGround;
   @Shadow
   public boolean wasSprinting;
   @Shadow
   private boolean autoJumpEnabled = true;
   @Shadow
   @Final
   public ClientPacketListener connection;
   @Shadow
   @Final
   protected Minecraft minecraft;
   @Shadow
   private boolean lastHorizontalCollision;
   private static final int POSITION_PACKET_INTERVAL_TICKS = 20;

   @Shadow
   @Override
   public abstract boolean isShiftKeyDown();

   /**
    * @author Southside
    * @reason Fire motion events and apply silent rotations to outgoing movement packets.
    */
   @Overwrite
   private void sendPosition() {
      if (!this.onGround()) {
         PlayerUtils.offGroundTicks++;
         PlayerUtils.onGroundTicks = 0;
      } else {
         PlayerUtils.offGroundTicks = 0;
         PlayerUtils.onGroundTicks++;
         PlayerUtils.lastGroundTicks = PlayerUtils.onGroundTicks;
      }

      this.sendIsSprintingIfNeeded();
      MotionEvent motionEvent = new MotionEvent(
         this.getX(), this.getY(), this.getZ(), this.getYRot(), this.getXRot(), this.onGround(), this.horizontalCollision, Stage.PRE
      );
      Southside.INSTANCE.getEventBus().postCancellable(motionEvent);
      float packetYaw = Disabler.wrapAngleTo(motionEvent.getYaw(), this.yRotLast);
      if (this.isControlledCamera()) {
         double deltaX = motionEvent.getX() - this.xLast;
         double deltaY = motionEvent.getY() - this.yLast;
         double deltaZ = motionEvent.getZ() - this.zLast;
         double deltaYaw = (double)(packetYaw - this.yRotLast);
         double deltaPitch = (double)(motionEvent.getPitch() - this.xRotLast);
         PlayerUtils.lastPitchDiff = Math.abs(deltaPitch);
         this.positionReminder++;
         boolean positionChanged = Mth.lengthSquared(deltaX, deltaY, deltaZ) > Mth.square(2.0E-4)
             || this.positionReminder >= POSITION_PACKET_INTERVAL_TICKS
             || motionEvent.isForceFullPacket();

         boolean rotationChanged = deltaYaw != 0.0 || deltaPitch != 0.0 || motionEvent.isForceFullPacket();

         if (positionChanged && rotationChanged) {
            this.connection
               .send(new PosRot(motionEvent.getX(), motionEvent.getY(), motionEvent.getZ(), packetYaw, motionEvent.getPitch(), motionEvent.isOnGround(), motionEvent.isHorizontalCollision()));
         } else if (positionChanged) {
            this.connection.send(new Pos(motionEvent.getX(), motionEvent.getY(), motionEvent.getZ(), motionEvent.isOnGround(), motionEvent.isHorizontalCollision()));
         } else if (rotationChanged) {
            this.connection.send(new Rot(packetYaw, motionEvent.getPitch(), motionEvent.isOnGround(), motionEvent.isHorizontalCollision()));
         } else if (this.lastOnGround != motionEvent.isOnGround() || this.lastHorizontalCollision != motionEvent.isHorizontalCollision()) {
            this.connection.send(new StatusOnly(motionEvent.isOnGround(), motionEvent.isHorizontalCollision()));
         } else if (motionEvent.isForceGroundPacket()) {
            this.connection.send(new StatusOnly(motionEvent.isOnGround(), motionEvent.isHorizontalCollision()));
         } else {
            PacketUtils.trackMovementPacket(new StatusOnly(motionEvent.isOnGround(), motionEvent.isHorizontalCollision()));
         }

         Disabler.flushBufferedPackets();
         if (positionChanged) {
            this.xLast = motionEvent.getX();
            this.yLast = motionEvent.getY();
            this.zLast = motionEvent.getZ();
            this.positionReminder = 0;
         }

         if (rotationChanged) {
            this.yRotLast = packetYaw;
            this.xRotLast = motionEvent.getPitch();
         }

         this.lastOnGround = motionEvent.isOnGround();
         this.lastHorizontalCollision = motionEvent.isHorizontalCollision();
         this.autoJumpEnabled = this.minecraft.options.autoJump().get();
         motionEvent.setPhase(Stage.POST);
         Southside.INSTANCE.getEventBus().postCancellable(motionEvent);
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/player/LocalPlayer;tick()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/player/AbstractClientPlayer;tick()V",
         shift = Shift.BEFORE,
         ordinal = 0
      )},
      cancellable = true
   )
   private void onTickInvoke(CallbackInfo callbackInfo) {
      PlayerUtils.setbackTickCounter++;
      PlayerTickEvent playerTickEvent = new PlayerTickEvent();
      Southside.INSTANCE.getEventBus().postCancellable(playerTickEvent);
      Minecraft.getInstance().handleKeybinds();
      if (PlayerUtils.jumpCooldownTicks > 0) {
         PlayerUtils.jumpCooldownTicks--;
         callbackInfo.cancel();
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/player/LocalPlayer;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/player/AbstractClientPlayer;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"
      )},
      cancellable = true
   )
   public void onMoveInvoke(MoverType movementType, Vec3 vec3d, CallbackInfo callbackInfo) {
      PlayerMoveEvent playerMoveEvent = new PlayerMoveEvent(vec3d.x, vec3d.y, vec3d.z);
      Southside.INSTANCE.getEventBus().postCancellable(playerMoveEvent);
      if (playerMoveEvent.isCancelled()) {
         super.move(movementType, new Vec3(playerMoveEvent.getX(), playerMoveEvent.getY(), playerMoveEvent.getZ()));
         callbackInfo.cancel();
      }
   }

   /**
    * @author Southside
    * @reason Let SprintPacketEvent override the sprint state sent to the server.
    */
   @Overwrite
   private void sendIsSprintingIfNeeded() {
      SprintPacketEvent sprintPacketEvent = new SprintPacketEvent(this.isSprinting());
      Southside.INSTANCE.getEventBus().postCancellable(sprintPacketEvent);
      if (!sprintPacketEvent.isCancelled()) {
         boolean sprinting = sprintPacketEvent.isSprinting();
         if (sprinting != this.wasSprinting) {
            Action mode = sprinting ? Action.START_SPRINTING : Action.STOP_SPRINTING;

            this.connection.send(new ServerboundPlayerCommandPacket(this, mode));
            this.wasSprinting = sprinting;
         }
      }
   }

   public MixinClientPlayerEntity(Level world, BlockPos blockPos, float yaw, GameProfile gameProfile) {
      super(world, gameProfile);
   }

   @ModifyExpressionValue(
      method = {"Lnet/minecraft/client/player/LocalPlayer;modifyInput(Lnet/minecraft/world/phys/Vec2;)Lnet/minecraft/world/phys/Vec2;"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"
      )}
   )
   private boolean modifyTickMovement(boolean originalSlowdown) {
      PlayerSlowdownEvent tickMovementEvent = new PlayerSlowdownEvent();
      Southside.INSTANCE.getEventBus().postCancellable(tickMovementEvent);
      return tickMovementEvent.isCancelled() ? false : originalSlowdown;
   }

   @Shadow
   protected abstract boolean isControlledCamera();

}
