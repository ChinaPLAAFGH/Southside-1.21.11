package dev.southside.module.impl.player;

import dev.southside.event.events.ItemUseEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.network.PacketUtils;
import dev.southside.utils.raytrace.ClientRayTraceUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class GhostHand extends Module {
   private static final double SEARCH_RANGE = 4.5;
   private static final double SAMPLE_STEP = 0.1;

   public GhostHand() {
      super(Category.Player, "GhostHand");
   }

   public boolean isInsideBlockBox(BlockPos position, Vec3 point) {
      return position != null && point != null
         && point.x >= position.getX() + 0.1 && point.x <= position.getX() + 0.9
         && point.y >= position.getY() + 0.1 && point.y <= position.getY() + 0.9
         && point.z >= position.getZ() + 0.1 && point.z <= position.getZ() + 0.9;
   }

   public BlockHitResult findContainerHit() {
      if (mc.player == null || mc.level == null) {
         return null;
      }
      float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
      Vec3 point = mc.player.getEyePosition(tickDelta);
      Vec3 step = mc.player.getViewVector(tickDelta).scale(SAMPLE_STEP);
      int samples = (int)(SEARCH_RANGE / SAMPLE_STEP);
      for (int index = 0; index <= samples; index++) {
         BlockPos position = new BlockPos((int)Math.floor(point.x), (int)Math.floor(point.y), (int)Math.floor(point.z));
         if (this.isContainer(mc.level.getBlockState(position)) && this.isInsideBlockBox(position, point)) {
            return ClientRayTraceUtil.getFacedContainerBlock(mc.player.getYRot(), mc.player.getXRot());
         }
         point = point.add(step);
      }
      return null;
   }

   @EventHandler
   public void onItemUse(ItemUseEvent event) {
      if (mc.player == null || mc.level == null) {
         return;
      }
      if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
         && this.isContainer(mc.level.getBlockState(hit.getBlockPos()))) {
         return;
      }
      BlockHitResult hit = this.findContainerHit();
      if (hit != null) {
         PacketUtils.sendSequencedPacket(sequence -> createInteractPacket(hit, sequence));
         event.setCancelled(true);
      }
   }

   public static ServerboundUseItemOnPacket createInteractPacket(BlockHitResult hit, int sequence) {
      return new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, hit, sequence);
   }

   public boolean isContainer(BlockState state) {
      return state.getBlock() instanceof ChestBlock || state.getBlock() instanceof EnderChestBlock || state.getBlock() instanceof ShulkerBoxBlock;
   }
}
