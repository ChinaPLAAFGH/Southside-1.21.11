package dev.southside.module.impl.misc;

import dev.southside.event.Stage;
import dev.southside.event.events.InteractItemEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.network.PacketUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult.Success;
import net.minecraft.world.InteractionResult.SwingSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.HitResult;

public class FuckOffHand extends Module {
    private boolean pendingSwapBack;

    public FuckOffHand() {
        super(Category.Misc, "FuckOffHand");
    }

    private static boolean isThrowableProjectile(ItemStack stack) {
        return stack != null && (stack.is(Items.SNOWBALL) || stack.is(Items.EGG));
    }

    @EventHandler
    public void onInteractItem(InteractItemEvent event) {
        if (mc.player == null || mc.gameMode == null || mc.hitResult == null
                || mc.hitResult.getType() != HitResult.Type.MISS
                || !isThrowableProjectile(mc.player.getOffhandItem())
                || event.getItemStack().is(Items.FIRE_CHARGE)) {
            return;
        }

        if (event.getHand() == InteractionHand.MAIN_HAND && !isThrowableProjectile(event.getItemStack())) {
            if (!(event.getItemStack().copy().getItem().use(mc.level, mc.player, InteractionHand.MAIN_HAND) instanceof Success)) {
                event.cancel();
            }
            return;
        }
        if (event.getHand() == InteractionHand.OFF_HAND && isThrowableProjectile(event.getItemStack())) {
            event.cancel();
            useOffhandProjectile();
        }
        pendingSwapBack = true;
    }

    private void useOffhandProjectile() {
        sendSwapHands();
        ItemStack mainHand = mc.player.getMainHandItem().copy();
        mc.player.setItemInHand(InteractionHand.MAIN_HAND, mc.player.getOffhandItem());
        mc.player.setItemInHand(InteractionHand.OFF_HAND, mainHand);
        if (mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND) instanceof Success success) {
            if (success.swingSource() == SwingSource.CLIENT) {
                mc.player.swing(InteractionHand.MAIN_HAND);
            }
            mc.gameRenderer.itemInHandRenderer.itemUsed(InteractionHand.MAIN_HAND);
        }
    }

    private static void sendSwapHands() {
        PacketUtils.sendPacket(new ServerboundPlayerActionPacket(Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN));
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (event.getState() != Stage.PRE || !pendingSwapBack) {
            return;
        }
        pendingSwapBack = false;
        if (mc.player != null && !isThrowableProjectile(mc.player.getOffhandItem())) {
            sendSwapHands();
        }
    }
}
