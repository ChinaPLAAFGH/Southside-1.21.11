package dev.southside.module.impl.movement;

import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.event.PacketDirection;
import dev.southside.event.events.MotionEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.PlayerMoveEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.player.FakePlayerEntity;
import dev.southside.utils.ChatUtils;
import dev.southside.utils.ItemUseUtil;
import dev.southside.utils.TimerUtil;
import dev.southside.utils.math.RandomUtils;
import dev.southside.utils.misc.BlinkUtils;
import dev.southside.utils.player.PlayerUtils;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.phys.Vec3;

public class Flight extends Module {
   public final Dropdown mode = new Dropdown("Mode", "Vanilla", "Vanilla", "Cubecraft", "CubeZoom");
   public final Slider horizontal = new Slider("Horizontal", 1.0F, 0.0F, 10.0F);
   public final Slider vertical = new Slider("Vertical", 0.78F, 0.0F, 5.0F);
   public final Slider speed = new Slider("Speed", 0.33, 0.1, 0.34, 0.01);
   public final Slider releaseDelay = new Slider("Release Delay", 300, 100, 2000, 50);
   public final Switch viewBobbing = new Switch("View Bobbing", true);
   private final TimerUtil releaseTimer = new TimerUtil();
   private final TimerUtil idleTimer = new TimerUtil();
   private boolean jumpCooldownSet;
   private boolean holdingPackets;
   private FakePlayerEntity fakePlayer;

   public Flight() {
      super(Category.Movement, "Flight");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      hideIf(horizontal.getLabel(), () -> mode.isMode("Cubecraft"));
      hideIf(vertical.getLabel(), () -> mode.isMode("Cubecraft"));
      hideIf(speed.getLabel(), () -> !mode.isMode("Cubecraft"));
      hideIf(releaseDelay.getLabel(), () -> !mode.isMode("CubeZoom"));
      hideIf(viewBobbing.getLabel(), () -> !mode.isMode("CubeZoom"));
   }

   @Override
   public void onEnable() {
      jumpCooldownSet = false;
      idleTimer.reset();
      if (mode.isMode("CubeZoom")) {
         if (mc.player != null && mc.level != null) {
            fakePlayer = new FakePlayerEntity(mc.player, mc.player.getGameProfile().name(), 20.0F, true);
            fakePlayer.spawned = true;
            fakePlayer.targeted = true;
            fakePlayer.spawn();
         }
         holdingPackets = BlinkUtils.startLag();
         releaseTimer.reset();
      }
   }

   @Override
   public void onDisable() {
      jumpCooldownSet = false;
      releasePackets();
      removeFakePlayer();
   }

   @EventHandler
   public void onSetWorld(SetWorldEvent event) {
      jumpCooldownSet = false;
      releasePackets();
      removeFakePlayer();
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (mc.player != null && mode.isMode("CubeZoom") && event.getDirection() == PacketDirection.SEND
         && fakePlayer != null && releaseTimer.hasElapsed(releaseDelay.getValue().intValue())) {
         applyPacketToFakePlayer(event.getPacket());
      }
   }

   @EventHandler
   public void onMotion(MotionEvent event) {
      setSuffix(mode.getCurrentValue());
      if (mc.player == null) {
         return;
      }
      if (holdingPackets && !BlinkUtils.blinking) {
         holdingPackets = false;
      }
      if (mode.isMode("Vanilla")) {
         applyFlightVelocity();
      } else if (mode.isMode("CubeZoom")) {
         if (!PlayerUtils.isMoving()) {
            releasePackets();
            return;
         }
         applyFlightVelocity();
         if (releaseTimer.hasElapsed(releaseDelay.getValue().intValue())) {
            if (holdingPackets) {
               BlinkUtils.flush();
            } else {
               holdingPackets = BlinkUtils.startLag();
            }
            releaseTimer.reset();
            if (fakePlayer != null) {
               fakePlayer.setPos(mc.player.position());
               fakePlayer.setYRot(mc.player.getYRot());
               fakePlayer.setXRot(mc.player.getXRot());
            }
         }
      }
   }

   private void applyFlightVelocity() {
      if (PlayerUtils.isMoving()) {
         double[] movement = PlayerUtils.getMovementVector(horizontal.getValue().floatValue());
         mc.player.setDeltaMovement(movement[0], 0.0, movement[1]);
      } else {
         mc.player.setDeltaMovement(Vec3.ZERO);
      }
      if (mc.options.keyJump.isDown()) {
         mc.player.setDeltaMovement(mc.player.getDeltaMovement().add(0.0, vertical.getValue().floatValue(), 0.0));
      }
      if (mc.options.keyShift.isDown()) {
         mc.player.setDeltaMovement(mc.player.getDeltaMovement().add(0.0, -vertical.getValue().floatValue(), 0.0));
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (mc.player == null) {
         return;
      }
      if (mode.isMode("CubeZoom")) {
         if (mc.isLocalServer()) {
            setEnabled(false);
            return;
         }
         if (!mc.player.onGround() && !PlayerUtils.isMoving()) {
            if (idleTimer.hasElapsed(3000L)) {
               if (mc.gui != null) {
                  mc.gui.getChat().addMessage(Component.empty().append(ChatUtils.chatPrefix).append(Component.literal("想死号?!")));
               }
               setEnabled(false);
            }
         } else {
            idleTimer.reset();
         }
      } else if (mode.isMode("Cubecraft") && !mc.player.onGround()) {
         double y = mc.player.isShiftKeyDown() ? -0.4 : mc.player.input.keyPresses.jump() ? 0.42 : 0.2;
         Vec3 velocity = new Vec3(mc.player.getDeltaMovement().x, y, mc.player.getDeltaMovement().z);
         double horizontalSpeed = (float)(RandomUtils.random.nextDouble() * (speed.getMax() - speed.getMin()) + speed.getMin());
         mc.player.setDeltaMovement(applyCubecraftMovement(velocity, horizontalSpeed));
         if (!jumpCooldownSet) {
            PlayerUtils.setJumpCooldown(6);
            jumpCooldownSet = true;
         }
      }
   }

   @EventHandler
   public void onPlayerMove(PlayerMoveEvent event) {
      if (mc.player != null && mode.isMode("Cubecraft")) {
         Vec3 movement = applyCubecraftMovement(new Vec3(event.getX(), event.getY(), event.getZ()), 1.0);
         event.setX(movement.x);
         event.setY(movement.y);
         event.setZ(movement.z);
      }
   }

   private Vec3 applyCubecraftMovement(Vec3 velocity, double horizontalSpeed) {
      boolean forward = mc.options.keyUp.isDown();
      boolean backward = mc.options.keyDown.isDown();
      boolean left = mc.options.keyLeft.isDown();
      boolean right = mc.options.keyRight.isDown();
      float yaw = mc.player.getYRot();
      if (forward) {
         yaw += left ? 45.0F : right ? -45.0F : 0.0F;
      } else if (backward) {
         yaw += 180.0F;
         yaw += left ? -45.0F : right ? 45.0F : 0.0F;
      } else if (left) {
         yaw += 90.0F;
      } else if (right) {
         yaw -= 90.0F;
      }
      return ItemUseUtil.applyHorizontalFriction(velocity, horizontalSpeed, 1.0, forward || backward || left || right, yaw);
   }

   private void applyPacketToFakePlayer(Packet<?> packet) {
      if (packet instanceof ServerboundMovePlayerPacket move
         && (packet instanceof Pos || packet instanceof Rot || packet instanceof PosRot)) {
         fakePlayer.setPos(move.getX(fakePlayer.getX()), move.getY(fakePlayer.getY()), move.getZ(fakePlayer.getZ()));
         if (!(packet instanceof Pos)) {
            fakePlayer.setYRot(move.getYRot(fakePlayer.getYRot()));
            fakePlayer.setYHeadRot(fakePlayer.getYRot());
            fakePlayer.setXRot(move.getXRot(fakePlayer.getXRot()));
         }
         fakePlayer.setOnGround(move.isOnGround());
      } else if (packet instanceof net.minecraft.network.protocol.game.ServerboundPlayerInputPacket input) {
         fakePlayer.setShiftKeyDown(input.input().shift());
      } else if (packet instanceof ServerboundPlayerCommandPacket command) {
         switch (command.getAction()) {
            case START_SPRINTING -> fakePlayer.setSprinting(true);
            case STOP_SPRINTING -> fakePlayer.setSprinting(false);
         }
      } else if (packet instanceof ServerboundSwingPacket swing) {
         fakePlayer.swing(swing.getHand());
      }
   }

   private void releasePackets() {
      if (holdingPackets) {
         BlinkUtils.reset();
         holdingPackets = false;
      }
   }

   private void removeFakePlayer() {
      if (fakePlayer != null) {
         if (fakePlayer.level() instanceof ClientLevel world) {
            world.removeEntity(fakePlayer.getId(), RemovalReason.DISCARDED);
         }
         fakePlayer = null;
      }
   }
}
