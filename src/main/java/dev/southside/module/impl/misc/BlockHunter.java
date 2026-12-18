package dev.southside.module.impl.misc;

import cc.polyfrost.oneconfig.config.core.OneColor;
import dev.southside.event.PacketDirection;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.Render3DEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.render.Render3D;
import dev.southside.utils.ChatUtils;
import java.awt.Color;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class BlockHunter extends Module {
    public final cc.polyfrost.oneconfig.config.options.impl.Color sideColor =
            new cc.polyfrost.oneconfig.config.options.impl.Color("Side Color", true, new OneColor(255, 120, 40, 60));
    public final cc.polyfrost.oneconfig.config.options.impl.Color lineColor =
            new cc.polyfrost.oneconfig.config.options.impl.Color("Line Color", true, new OneColor(255, 120, 40, 160));

    private final Set<BlockPos> hiddenBlocks = ConcurrentHashMap.newKeySet();

    public BlockHunter() {
        super(Category.Misc, "BlockHunter");
    }

    private void onBlockUpdate(BlockPos position, BlockState state) {
        if (position == null || state == null || mc.level == null) {
            return;
        }
        if (state.isAir()) {
            hiddenBlocks.remove(position);
        } else if (mc.level.getBlockState(position).isAir()) {
            BlockPos block = position.immutable();
            if (hiddenBlocks.add(block)) {
                mc.execute(() -> ChatUtils.info(
                        "Detected a hider! (" + block.getX() + ", " + block.getY() + ", " + block.getZ() + ")"));
            }
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.getDirection() != PacketDirection.RECEIVE || mc.level == null) {
            return;
        }
        if (event.getPacket() instanceof ClientboundBlockUpdatePacket update) {
            onBlockUpdate(update.getPos(), update.getBlockState());
        } else if (event.getPacket() instanceof ClientboundSectionBlocksUpdatePacket updates) {
            updates.runUpdates(this::onBlockUpdate);
        }
    }

    @EventHandler
    public void onRender3D(Render3DEvent event) {
        if (mc.level == null || hiddenBlocks.isEmpty()) {
            return;
        }
        Color sides = sideColor.getValue().toJavaColor();
        Color lines = lineColor.getValue().toJavaColor();
        for (BlockPos position : hiddenBlocks) {
            AABB box = new AABB(position);
            Render3D.boxSides(box, sides);
            Render3D.boxLines(box, lines);
        }
    }

    @Override
    public void onDisable() {
        hiddenBlocks.clear();
        super.onDisable();
    }

    @EventHandler
    public void onSetWorld(SetWorldEvent event) {
        hiddenBlocks.clear();
    }
}
