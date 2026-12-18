package dev.southside.module.impl.misc;

import dev.southside.event.Stage;
import dev.southside.event.events.TickEvent;
import dev.southside.manager.ServerPacketManager;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.combat.KillAura;
import dev.southside.module.impl.player.InvManager;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.ChatUtils;
import dev.southside.utils.network.PacketUtils;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.types.Rotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;

public class AutoGApple extends Module {
    public static boolean appleUsed;

    private boolean awaitingAppleSwap;
    private boolean pendingOffhandSwap;

    public AutoGApple() {
        super(Category.Misc, "AutoGApple", "Retard");
    }

    @Override
    public void onEnable() {
        pendingOffhandSwap = true;
        appleUsed = false;
        awaitingAppleSwap = false;
    }

    @Override
    public void onDisable() {
        appleUsed = false;
        awaitingAppleSwap = false;
        pendingOffhandSwap = false;
    }

    private static ServerboundUseItemPacket createUseItemPacket(int sequence) {
        Rotation rotation = RotationUtils.getRotationSafely();
        return new ServerboundUseItemPacket(InteractionHand.OFF_HAND, sequence, rotation.yaw, rotation.pitch);
    }

    private static void swapHands() {
        PacketUtils.sendPacket(new ServerboundPlayerActionPacket(Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN));
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (event.getState() != Stage.PRE || mc.player == null || mc.gameMode == null) {
            return;
        }
        if (pendingOffhandSwap) {
            pendingOffhandSwap = false;
            swapHands();
            ChatUtils.info("1swap");
            awaitingAppleSwap = true;
        }
        if (awaitingAppleSwap && mc.player.getMainHandItem().is(Items.GOLDEN_APPLE)) {
            awaitingAppleSwap = false;
            ServerPacketManager.setup();
            swapHands();
            ChatUtils.info("2swap");
            appleUsed = true;
            PacketUtils.sendSequencedPacket(AutoGApple::createUseItemPacket);
            KillAura.attackTimer.reset();
        }
        if (appleUsed) {
            InvManager.clickDelay.reset();
        }
    }
}
