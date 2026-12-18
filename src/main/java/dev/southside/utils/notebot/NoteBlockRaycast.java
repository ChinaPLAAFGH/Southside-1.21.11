package dev.southside.utils.notebot;

import dev.southside.utils.types.Rotation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

// 墙检独立于转头：开启时射线检查整个世界，关闭时只检查目标方块。
public final class NoteBlockRaycast {
    private NoteBlockRaycast() { }

    public static BlockHitResult hit(LocalPlayer player, ClientLevel level, BlockPos pos, Rotation rotation, boolean wallCheck) {
        if (rotation == null) return null;
        Vec3 eyes = player.getEyePosition();
        Vec3 end = eyes.add(Vec3.directionFromRotation(rotation.pitch, rotation.yaw).scale(player.blockInteractionRange()));
        return trace(player, level, pos, eyes, end, wallCheck);
    }

    /** 获取目标的实际命中点和面，不要求玩家摄像机朝向目标。 */
    public static BlockHitResult target(LocalPlayer player, ClientLevel level, BlockPos pos, boolean wallCheck) {
        Vec3 eyes = player.getEyePosition();
        Vec3 end = eyes.add(Vec3.atCenterOf(pos).subtract(eyes).normalize().scale(player.blockInteractionRange()));
        return trace(player, level, pos, eyes, end, wallCheck);
    }

    private static BlockHitResult trace(LocalPlayer player, ClientLevel level, BlockPos pos,
                                        Vec3 eyes, Vec3 end, boolean wallCheck) {
        if (!level.getWorldBorder().isWithinBounds(pos) || !player.isWithinBlockInteractionRange(pos, 0.0)) return null;
        BlockHitResult hit;
        if (wallCheck) {
            hit = level.clip(new ClipContext(
                    eyes, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        } else {
            var state = level.getBlockState(pos);
            hit = level.clipWithInteractionOverride(eyes, end, pos, state.getShape(level, pos), state);
        }
        return hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos) ? hit : null;
    }
}
