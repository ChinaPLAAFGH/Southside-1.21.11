package dev.southside.module.impl.world;

import dev.southside.utils.render.Glass;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;

import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.renderer.scissor.ScissorHelper;
import dev.southside.event.Stage;
import dev.southside.manager.PacketOrderManager;
import dev.southside.manager.ServerPacketManager;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.*;
import dev.southside.module.Category;
import dev.southside.module.Module;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.render.Render3D;
import dev.southside.utils.BlockData;
import dev.southside.utils.ChatUtils;
import dev.southside.utils.InventoryUtil;
import dev.southside.utils.math.MathUtils;
import dev.southside.utils.math.RandomUtils;
import dev.southside.utils.misc.BlinkUtils;
import dev.southside.utils.network.PacketUtils;
import dev.southside.utils.player.*;
import dev.southside.utils.raytrace.ClientRayTraceUtil;
import dev.southside.utils.rotation.MoveFixMode;
import dev.southside.utils.rotation.Priority;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.types.Rotation;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import java.awt.*;
import java.util.*;
import java.util.List;

import static java.lang.Math.*;

public class Scaffold extends Module {
    public Scaffold() {
        super(Category.World, "Scaffold", "自动打撸");
    }
    public final Dropdown mode = new Dropdown("Mode", "Telly", "Telly", "Snap", "Normal");
    public final Switch alwaysUpdateRot = new Switch("Always Update Rotation", false);
    public final Slider placeTick = new Slider("PlaceTick", 1, 1, 5, 1);
    public final Slider rotTick = new Slider("RotationTick", 1, 1, 5, 1);
    public final Switch spoofItem = new Switch("Spoof Item", true);
    public final Switch noSwing = new Switch("No Swing", false);
    public final Switch eagle = new Switch("Eagle", false);
    public final Switch snap = new Switch("Snap", false);
    public final Switch noUptelly = new Switch("No Uptelly", true);
    public final Switch godBridge = new Switch("GodBridge", false);
    public final Switch smoothed = new Switch("Heypixel UpTelly", true);
    public final Switch safeMode = new Switch("Safe Mode", false);
    public final Switch testOnGround = new Switch("Test OnGround", false);
    public final Switch fixRotation = new Switch("Fix Rotation", true);
    public final Switch randomSlow = new Switch("SlowUpTelly", false);
    public final Switch blockFly = new Switch("Block Fly", false);
//    public final Switch grimRotation = new Switch("Grim rotation", true);
    public final Switch abuseRotation = new Switch("Abuse Rotation", false);
    public final Dropdown blockSlotMode = new Dropdown("Block Slot Mode", "Farthest", "Farthest", "Most Blocks");
    public final Dropdown jumpMode = new Dropdown("Jump Mode", "Normal", "Parkour", "Normal", "None");
    public final Slider safeDistance = new Slider("Clutch Safe Distance", 4.5d, 1d, 5d, 0.25d);
    public final Slider tellyEagleTick = new Slider("EagleTick", 1, 1, 5, 1);
    public final Slider keepEagleSneakTick = new Slider("KeepEagleTick", 1, 1, 5, 1);
    public final Switch dbgV = new Switch("Debug", false);
    public final Switch keepFoV = new Switch("Keep FoV", true);
    public final Slider fovValue = new Slider("Fov", 1.1, 1.0, 2.1, 0.05);
    public final Switch mark = new Switch("Mark", true);
    private final Switch duplicateRotPlace = new Switch("DuplicateRotPlace", true);
    private final Switch interactItem = new Switch("Interact Item Before Place", false);

    private final cc.polyfrost.oneconfig.config.options.impl.Color markSideColor = new cc.polyfrost.oneconfig.config.options.impl.Color("Mark Side Color", true, new OneColor(255, 255, 255, 70));
    private final cc.polyfrost.oneconfig.config.options.impl.Color markLineColor = new cc.polyfrost.oneconfig.config.options.impl.Color("Mark Line Color", true, new OneColor(255, 255, 255, 150));

    public final Switch blockCount = new Switch("BlockCount", "BlockCount", true);
    public final Dropdown blockCountStyle = new Dropdown("BlockCount Style", "Retro", "Retro", "Old");
    public final Slider blockCountOffset = new Slider("BlockCount Y Offset", 0, 0, 200, 1);
    public static final List<Block> invalidBlocks = Arrays.asList(
            Blocks.ENCHANTING_TABLE, Blocks.OAK_SIGN, Blocks.CHEST, Blocks.ENDER_CHEST,
            Blocks.TRAPPED_CHEST, Blocks.ANVIL, Blocks.SAND, Blocks.COBWEB, Blocks.TORCH,
            Blocks.CRAFTING_TABLE, Blocks.FURNACE, Blocks.WATER_CAULDRON, Blocks.DISPENSER,
            Blocks.STONE_PRESSURE_PLATE, Blocks.BAMBOO_PRESSURE_PLATE, Blocks.NOTE_BLOCK,
            Blocks.DROPPER, Blocks.TNT, Blocks.REDSTONE_TORCH, Blocks.DAYLIGHT_DETECTOR,
            Blocks.OAK_SIGN, Blocks.BIRCH_SIGN, Blocks.SPRUCE_SIGN, Blocks.JUNGLE_SIGN,
            Blocks.ACACIA_SIGN, Blocks.DARK_OAK_SIGN, Blocks.MANGROVE_SIGN, Blocks.CHERRY_SIGN,
            Blocks.BAMBOO_SIGN, Blocks.CRIMSON_SIGN, Blocks.WARPED_SIGN,
            Blocks.OAK_HANGING_SIGN, Blocks.BIRCH_HANGING_SIGN, Blocks.SPRUCE_HANGING_SIGN, Blocks.JUNGLE_HANGING_SIGN,
            Blocks.ACACIA_HANGING_SIGN, Blocks.DARK_OAK_HANGING_SIGN, Blocks.MANGROVE_HANGING_SIGN, Blocks.CHERRY_HANGING_SIGN,
            Blocks.BAMBOO_HANGING_SIGN, Blocks.CRIMSON_HANGING_SIGN, Blocks.WARPED_HANGING_SIGN);

    private SlotData slot, blockSlot;
    int count;
    int lastCount = 0;
    private int startHotbarCount = 1;
    private boolean canPlace;
    private BlockData blockData;
    private BlockData lastBlockData;
    private int rotateCount = 0;
    private double posY;
    private BlockPos lastPlacePosition = null;
    private int tellyJumpTicks;
    private boolean waitingForEagleSneak;
    private Rotation lastRotation;
    private Rotation rot;
    private double boxExpand = 0.15;
    int oldSlot;
    int placeCount = 0;
    int ups = 0;

    @Override
    public void onEnable() {
        placeCount = 0;
        ups = 0;
        if (mc.player == null) return;
        if (blockFly.getValue()) ServerPacketManager.reset(true);
        this.boxExpand = RandomUtils.nextDouble(0.1, 0.2);

        lastRotation = new Rotation(mc.player.getYRot(), mc.player.getXRot());
        this.slot = new SlotData(mc.player.getInventory().getSelectedSlot(), InteractionHand.MAIN_HAND);
        this.oldSlot = mc.player.getInventory().getSelectedSlot();
        this.blockSlot = null;
        startHotbarCount = Math.max(1, getBlockCountHotbar());
        blockData = null;
        canPlace = true;
        lastPlacePosition = null;

        tellyJumpTicks = 0;
        waitingForEagleSneak = false;

        rot = null;
        super.onEnable();
    }

    @Override
    public void initPostRunnable() {
        super.initPostRunnable();
        hideIf(jumpMode.getLabel(), () -> !mode.isMode("Telly"));
        hideIf(placeTick.getLabel(), () -> !mode.isMode("Telly"));
        hideIf(smoothed.getLabel(), () -> !mode.isMode("Telly"));
        hideIf(safeMode.getLabel(), () -> !smoothed.getValue());
        hideIf(godBridge.getLabel(), () -> !mode.isMode("Normal"));
        hideIf(tellyEagleTick.getLabel(), () -> !eagle.getValue());
        hideIf(keepEagleSneakTick.getLabel(), () -> !eagle.getValue());
        hideIf(fovValue.getLabel(), () -> !keepFoV.getValue());
        hideIf(markLineColor.getLabel(), () -> !mark.getValue());
        hideIf(markSideColor.getLabel(), () -> !mark.getValue());
        hideIf(blockCountStyle.getLabel(), () -> !blockCount.getValue());
        hideIf(blockCountOffset.getLabel(), () -> !blockCount.getValue());
    }

    @Override
    public void onDisable() {
        if (mc.player == null) return;
        mc.player.getInventory().setSelectedSlot(slot.slot());
        mc.player.getInventory().setSelectedSlot(oldSlot);
        mc.options.keyShift.setDown(false);
        MovementUtils.resetMove();
//        if (blockFly.getValue()) ServerPacketManager.reset();
        super.onDisable();
    }

    @EventHandler
    public void onFoV(UpdateFoVEvent event) {
        if (keepFoV.getValue() && PlayerUtils.isMoving()) {
            event.setFov(fovValue.getValue().floatValue() + PlayerUtils.getMoveSpeedEffectAmplifier() * 0.13F);
        }
    }

    @EventHandler
    public void onRender3D(Render3DEvent event) {
        if (lastPlacePosition != null && mark.getValue()) {
            var box = new AABB(lastPlacePosition);

            Render3D.boxLines(box, markLineColor.getValue().toJavaColor());
            Render3D.boxSides(box, markSideColor.getValue().toJavaColor());
        }
    }

    @EventHandler
    public void onRender2D(Render2DEvent event) {
        if (!this.isEnabled() || mc.player == null || !blockCount.getValue()) return;
        int newCount = Math.max(0, getBlockCountHotbar());
        if (newCount > startHotbarCount) {
            startHotbarCount = newCount;
        }
        float rate = Mth.clamp((float) newCount / startHotbarCount, 0f, 1f);
        float centerX = mc.getWindow().getGuiScaledWidth() / 2f;
        float centerY = mc.getWindow().getGuiScaledHeight() / 2f;
        float y = centerY + 15f + blockCountOffset.getValue().floatValue();

        if (blockCountStyle.isMode("Old")) {
            String text = newCount + " Blocks";
            int x = Math.round(centerX - (mc.font.width(text) / 2f));
            event.getDrawContext().drawString(mc.font, text, x, Math.round(y), getBlockCountColor(newCount), true);
            lastCount = newCount;
            count = newCount;
            return;
        }
        if (blockCountStyle.isMode("Retro")) {
            ItemStack displayStack = getHeldBlockStack();

            float scale = 1.0f;
            float height = 26f * scale;
            float radius = 5f * scale;
            float pad = 5f * scale;
            float itemSize = 18f * scale;
            float itemOffsetX = 4f * scale;
            float textSize = 10f * scale;
            float labelSize = 10f * scale;
            float textOffsetY = 0f * scale;

            NanoVGHelper nanoVGHelper = NanoVGHelper.INSTANCE;
            ScissorHelper scissorHelper = ScissorHelper.INSTANCE;

            float[] textWidth = {0f};
            String label = "Blocks";
            String countText = String.valueOf(newCount);
            float gap = 3f * scale;

            nanoVGHelper.setupAndDraw(true, vg -> {
                float labelWidth = nanoVGHelper.getTextWidth(vg, label, labelSize, Fonts.REGULAR);
                float countWidth = nanoVGHelper.getTextWidth(vg, countText, textSize, Fonts.SEMIBOLD);
                textWidth[0] = labelWidth + gap + countWidth;

                float width = itemOffsetX + itemSize + pad + textWidth[0] + pad;
                float x = centerX - (width / 2f);

                int bg = new Color(0, 0, 0, 90).getRGB();
                int revert = new Color(255, 255, 255, 90).getRGB();
                int textColor = getBlockCountColor(newCount);
                int revertedTextColor = getBlockCountColor_Black(newCount);
                labelWidth = nanoVGHelper.getTextWidth(vg, label, labelSize, Fonts.REGULAR);

                float rightAreaLeft = x + itemOffsetX + itemSize + pad;
                float rightAreaRight = x + width - pad;
                float rightAreaWidth = Math.max(0f, rightAreaRight - rightAreaLeft);
                float groupWidth = textWidth[0];
                float groupX = rightAreaLeft + Math.max(0f, (rightAreaWidth - groupWidth) / 2f);

                float labelY = y + (height / 2f) + textOffsetY;
                float countY = y + (height / 2f) + textOffsetY;
                var scissor = scissorHelper.scissor(vg, x + width * rate, y, width - width * rate, height);
                // 先画底色
                Glass.control(vg, x, y, width, height, radius, Glass.Style.DARK, 1.0F);
                nanoVGHelper.drawText(vg, label, groupX, labelY, new Color(220, 220, 220).getRGB(), labelSize, Fonts.REGULAR);
                nanoVGHelper.drawText(vg, countText, groupX + labelWidth + gap, countY, textColor, textSize, Fonts.SEMIBOLD);
                scissorHelper.resetScissor(vg, scissor);
                // 再用 scissor 画进度层（只裁切宽度，不裁切高度）
                var scissor1 = scissorHelper.scissor(vg, x, y, width * rate, height);
                nanoVGHelper.drawRoundedRect(vg, x, y, width, height, revert, radius);
                nanoVGHelper.drawText(vg, label, groupX, labelY, new Color(0, 0, 0, 204).getRGB(), labelSize, Fonts.REGULAR);
                nanoVGHelper.drawText(vg, countText, groupX + labelWidth + gap, countY, revertedTextColor, textSize, Fonts.SEMIBOLD);
                scissorHelper.resetScissor(vg, scissor1);
            });
            if (!displayStack.isEmpty()) {
                float width = itemOffsetX + itemSize + pad + textWidth[0] + pad;
                float x = centerX - (width / 2f);
                float itemX = x + itemOffsetX;
                float itemY = y + ((height - itemSize) / 2f);
                float itemScale = (itemSize / 16f);

                var matrices = event.getDrawContext().pose();
                matrices.pushMatrix();
                matrices.translate(itemX, itemY);
                matrices.scale(itemScale, itemScale);
                event.getDrawContext().renderItem(displayStack, 0, 0);
                matrices.popMatrix();
            }
        }

        lastCount = newCount;
        count = newCount;
    }

    @EventHandler
    public void onHeldItem(UpdateHeldItemEvent event) {
        if (spoofItem.getValue() && event.getHand() == InteractionHand.MAIN_HAND) {
            event.setItem(mc.player.getInventory().getItem(this.oldSlot));
        }
    }

    private void updateJumpInput(MovementInputEvent event) {
        if (mc.player == null || mc.level == null || blockSlot == null || blockSlot.check()
                || !mc.player.onGround() || mc.player.isPassenger() || mc.player.getAbilities().flying
                || mc.player.isInWater() || mc.player.isInLava() || event.isJump()) {
            return;
        }

        boolean moving = event.isForward() != event.isBackward() || event.isLeft() != event.isRight();
        int groundDelay = smoothed.getValue() && safeMode.getValue() && !testOnGround.getValue() ? 1 : 0;
        if (!moving || PlayerUtils.onGroundTicks <= groundDelay || !mode.isMode("Telly")) {
            return;
        }

        // Let vanilla apply the jump and include it in the same tick's PlayerInput packet.
        switch (jumpMode.getMode()) {
            case "None" -> {
            }
            case "Normal" -> event.setJump(true);
            case "Parkour" -> {
                double yaw = toRadians(mc.player.getYRot());
                double forwardX = -sin(yaw);
                double forwardZ = cos(yaw);
                BlockPos frontPos1 = BlockPos.containing(
                        mc.player.getX() + forwardX, mc.player.getY() - 0.1, mc.player.getZ() + forwardZ);
                BlockPos frontPos2 = BlockPos.containing(
                        mc.player.getX() + forwardX * 2, mc.player.getY() - 0.1, mc.player.getZ() + forwardZ * 2);
                if (mc.level.getBlockState(frontPos1).isAir() || mc.level.getBlockState(frontPos2).isAir()) {
                    event.setJump(true);
                }
            }
        }

        if (event.isJump() && eagle.getValue()) {
            waitingForEagleSneak = true;
            tellyJumpTicks = 0;
        }
    }

    private Rotation getBRot(boolean forceRotation) {
        Rotation rotation = blockData != null ? RotationUtils.getClosestToBlockFace(blockData.pos(), blockData.facing(), RotationUtils.getServerRotation().yaw, RotationUtils.getServerRotation().pitch) : null;
        if (rotation == null) {
            if (RotationUtils.normalizeYawDiff(mc.player.getYRot() + 100f, RotationUtils.getServerRotation().yaw) < RotationUtils.normalizeYawDiff(mc.player.getYRot() - 100f, RotationUtils.getServerRotation().yaw)) {
                rotation = new Rotation(mc.player.getYRot() + 100f, RotationUtils.getServerRotation().pitch);
            } else {
                rotation = new Rotation(mc.player.getYRot() - 100f, RotationUtils.getServerRotation().pitch);
            }
        }
        if (MovementUtils.cancelMove) {
            return RotationUtils.getClosestToBlockFace(blockData.pos(), blockData.facing(), RotationUtils.getServerRotation().yaw, RotationUtils.getServerRotation().pitch);
        }
        double diff = RotationUtils.yawDiffDirectly(rotation.yaw, RotationUtils.getServerRotation().yaw);
        if (mode.isMode("Telly")) {
            if (mc.options.keyJump.isDown() && noUptelly.getValue()) {
                return rotation;
            }
            if (mc.options.keyJump.isDown() && randomSlow.getValue()) {
                ups++;
                if (ups %2 == 0) {
                    return rotation;
                }
            }
            if (smoothed.getValue() && (PlayerUtils.offGroundTicks < rotTick.getValue().intValue() || safeMode.getValue())) {
                if (PlayerUtils.onGroundTicks > 0) {
                    if (safeMode.getValue() && (!testOnGround.getValue() || mc.options.keyJump.isDown())) {
                        switch (PlayerUtils.onGroundTicks) {
                            case 1 : {
                                if (!forceRotation) {
                                    rotation.yaw = RotationUtils.getServerRotation().getYaw() + RotationUtils.smooth((float) diff, (float) (diff / 2f));
                                    rotation.pitch = 75.5f;
                                } else {
                                    rotation = RotationUtils.getClosestToBlockFace(blockData.pos(), blockData.facing(), mc.player.getYRot(), RotationUtils.getServerRotation().pitch);
                                }
                                mc.player.noJumpDelay = 2;
//                                MovementUtils.cancelMove();
                                break;
                            }
                            case 2 : {
                                return new Rotation(mc.player.getYRot(), 75.5f);
                            }
                        }
                    } else {
                        return new Rotation(mc.player.getYRot(), 75.5f);
                    }
                } else {
                    float smooth = switch (PlayerUtils.offGroundTicks) {
                        case 1 -> 80f;
                        default -> 50.0f;
                    };
                    smooth -= RandomUtils.generateRandomFloat(0.001f, 0.005f);
                    rotation.yaw = RotationUtils.getServerRotation().getYaw() + RotationUtils.smooth((float) diff, smooth);
                }
            } else {
                if (snap.getValue() && mc.options.keyJump.isDown()) {
                    if (lastBlockData == null || PlayerUtils.offGroundTicks < rotTick.getValue().intValue()) {
                        return new Rotation(mc.player.getYRot(), 85.0F + (float) Math.random());
                    }
                } else {
                    if (PlayerUtils.offGroundTicks < rotTick.getValue().intValue()) {
                        return new Rotation(mc.player.getYRot(), 85.0F + (float) Math.random());
                    }
                }
            }
        }
        if (lastRotation != null && blockData != null && ClientRayTraceUtil.didHitBlockFace(mc.player, lastRotation.yaw, lastRotation.pitch, blockData.pos(), blockData.facing(), true)) {
            return lastRotation;
        }
        if (blockData != null && !alwaysUpdateRot.getValue() && PlayerUtils.offGroundTicks >= rotTick.getValue().intValue()) {
            if (!ClientRayTraceUtil.didHitBlockFace(mc.player, rotation.yaw, rotation.pitch, blockData.pos(), blockData.facing(), true) && PlayerUtils.offGroundTicks >= rotTick.getValue().intValue()) {
                lastRotation.yaw += (float) Math.random();
                return lastRotation;
            }
        }
        lastRotation = rotation;
        return rotation;
    }

    private void place() {
        if (blockData != null && !BlinkUtils.blinking) {
            if (RotationUtils.getRotation() == null) {
                return;
            }

            if (mc.gameMode == null)
            {
                return;
            }

            if (!canPlace) {
                return;
            }
            BlockHitResult block = ClientRayTraceUtil.getFacedBlock(RotationUtils.getRotation().yaw, RotationUtils.getRotation().pitch);
            if (!ClientRayTraceUtil.didHitBlockFace(mc.player, RotationUtils.getRotation().yaw, RotationUtils.getRotation().pitch, blockData.pos(), blockData.facing(), true)) {
                return;
            }
            if (this.blockSlot.hand().equals(InteractionHand.MAIN_HAND)) {
                mc.player.getInventory().setSelectedSlot(this.blockSlot.slot());
            }
            if (duplicateRotPlace.getValue() && PlayerUtils.lastPitchDiff > 2.0d) {
                double xDiff = Math.abs(PlayerUtils.lastPitchDiff - PlayerUtils.lastPlacePitchDiff);
                if (xDiff < 0.0001d) {
                    return;
                }
            }
            if (blockFly.getValue()) {
                if (!ServerPacketManager.deSyncing) {
                    ServerPacketManager.setup();
                }
                if (placeCount == 0) {
                    PacketUtils.sendPacketNoEvent(new ServerboundPlayerActionPacket(
                            ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,
                            new BlockPos(0, 0, 0),
                            Direction.DOWN
                    ));
                    PacketOrderManager.swap = true;
                }
            }
            if (interactItem.getValue()) {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
//                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            }
            InteractionResult result = mc.gameMode.useItemOn(mc.player, this.blockSlot.hand(), block);
            PacketOrderManager.rightClicking = true;
            if (result == InteractionResult.SUCCESS) {
                placeCount++;
                lastPlacePosition = blockData.pos().relative(blockData.facing());
                if (PlayerUtils.lastPitchDiff > 0.0d) {
                    PlayerUtils.lastPlacePitchDiff = PlayerUtils.lastPitchDiff;
                }
                if (noSwing.getValue()) {
                    PacketUtils.sendPacket(new ServerboundSwingPacket(this.blockSlot.hand()));
                } else {
                    mc.player.swing(this.blockSlot.hand());
                }
            }
        }
    }

    @EventHandler
    public void onPlace(PlaceEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void onRotationApplied(RotationAppliedEvent event) {
//        if (PlayerUtils.onGroundTicks == 1 && safeMode.getValue()) {
//            double diff = RotationUtils.yawDiffDirectly(mc.player.getYaw(), RotationUtils.getServerRotation().yaw);
//            ChatUtils.info("sp");
//            PacketUtils.spoofRotation(new Rotation(RotationUtils.getServerRotation().getYaw() + RotationUtils.smooth((float) diff, (float) (diff / 2f)), mc.player.getPitch()));
//        }
        if (abuseRotation.getValue() && RotationUtils.rotation != null) {
            rotationAbuse(30f, RotationUtils.rotation.yaw);
        }
        place();
    }
    @EventHandler
    public void onPostTick(TickEvent event) {
        if (event.getState().equals(Stage.POST)) {
            if (blockFly.getValue() && ServerPacketManager.deSyncTick > 16) {
                ServerPacketManager.releaseTick(true);
            }
        }
    }

    @EventHandler
    public void onRotation(RotationEvent event) {
        this.blockSlot = null;

        if (InventoryUtil.isFullBlock(mc.player.getOffhandItem()) && isValid(mc.player.getOffhandItem().getItem())) {
            this.blockSlot = new SlotData(SlotUtils.OFFHAND, InteractionHand.OFF_HAND);
        }

        if (blockSlot == null && !blockSlotMode.isMode("Most Blocks")) {
            if (InventoryUtil.isFullBlock(mc.player.getMainHandItem()) && isValid(mc.player.getMainHandItem().getItem())) {
                this.blockSlot = new SlotData(mc.player.getInventory().getSelectedSlot(), InteractionHand.MAIN_HAND);
            }
        }

        if (blockSlot == null) {
            int hotbarSlot = getHotbarBlockSlot();
            if (hotbarSlot != -1) {
                this.blockSlot = new SlotData(hotbarSlot, InteractionHand.MAIN_HAND);
            }
        }

        if (this.blockSlot == null || blockSlot.check()) {
            return;
        }
        if (!RotationUtils.accepted(this.rotationPriority())) return;
        if (mc.player.onGround()) {
            posY = floor(mc.player.getY() - 1);
        }

        if (mc.options.keyJump.isDown()) {
            posY = mc.player.getBlockY() - 1;
        }
        BlockData possible = ClientRayTraceUtil.isIgnoredBlock(mc.level.getBlockState(
                new BlockPos(
                        (int) floor(mc.player.getX()),
                        (int) floor(mc.player.getY()),
                        (int) floor(mc.player.getZ()))
        )) ?
                getBlockData(new BlockPos(
                        (int) floor(mc.player.getX()),
                        (int) posY,
                        (int) floor(mc.player.getZ()))
                ) : null;
        if (possible != null) {
            blockData = possible;
        }

        lastBlockData = possible;


        if (mode.isMode("Normal")) {
            canPlace = true;
        } else if (mode.isMode("Snap")) {
            canPlace = doesNotContainBlock(1);
        } else {
            canPlace = PlayerUtils.offGroundTicks >= placeTick.getValue().intValue();
            if (safeMode.getValue() && testOnGround.getValue() && !canPlace && mc.options.keyJump.isDown()) {
                canPlace = PlayerUtils.onGroundTicks == 1;
            }
        }

        if (this.blockSlot.hand().equals(InteractionHand.MAIN_HAND)) {
            mc.player.getInventory().setSelectedSlot(this.blockSlot.slot);
        }
        FallingPlayer fallingPlayer = new FallingPlayer(mc.player); //玩家预测
        boolean reachable = true;
//                if (mc.player.getVelocity().getY() < -0.1) {
        fallingPlayer.calculate(1);
        Vec3 nextEyePos = fallingPlayer.getEyePos();//1tick后的eyepos
        fallingPlayer.calculate(1); //再预测1tick
        BlockData placement = getBlockData(new BlockPos((int) floor(mc.player.getX()), (mc.player.getBlockY() - 1), (int) floor(mc.player.getZ()))); //无samey搜寻方块
        boolean forceRotation = false;
        if (placement != null) {
            if (safeMode.getValue() && testOnGround.getValue() && PlayerUtils.onGroundTicks == 1 && mc.options.keyJump.isDown()) {
                forceRotation = true;
            }
            double distance = nextEyePos.distanceTo(placement.pos().getCenter());
            if (distance >= safeDistance.getDouble() || placement.pos().getY() > fallingPlayer.getY()) { // 这是大kb自救逻辑
                canPlace = true;
                reachable = false;
//                strict = true;
                blockData = lastBlockData = placement;
            }
        }
        if (blockData != null) {
            var box = new AABB(this.blockData.pos())
                    .setMinY(this.blockData.pos().getY() - 1)
                    .setMaxY(this.blockData.pos().getY() + 1);
            if (blockData.pos().getY() > fallingPlayer.getY() && !box.contains(mc.player.position())) { //!box.contains(mc.player.getPos())这是防止碰撞箱冲突
                canPlace = true;
                reachable = false;
                posY = mc.player.getBlockY() - 1;// 普通下落自救
                blockData = lastBlockData = getBlockData(new BlockPos((int) floor(mc.player.getX()), (int) floor(posY), (int) floor(mc.player.getZ())));
            }
        }
//                }
        if (!reachable && rotateCount < 8) {
            if (dbgV.getValue() && rotateCount == 1) {
                ChatUtils.info("working");
            }
            MovementUtils.cancelMove();
            rotateCount++;
        } else {
            rotateCount = 0;
        }
        rot = getBRot(forceRotation);
        if (duplicateRotPlace.getValue()) {
            rot.pitch -= RandomUtils.generateRandomFloat(0.001f, 0.003f);
            rot.yaw -= RandomUtils.generateRandomFloat(0.0001f, 0.0003f);
            do {
                rot.pitch -= RandomUtils.generateRandomFloat(0.001f, 0.003f); //drp dis
            } while (rot.pitch > 90f);
            if (rot.pitch < -90f) {
                rot.pitch = -90f;
            }
        }
        if (didHitBlockFace(blockData, rot)) {
            MovementUtils.resetMove();
            rotateCount = 0;
        }
        if (fixRotation.getValue()) {
            if (rot != null) {
                rot.fixedSensitivity(mc.options.sensitivity().get().floatValue());
            }
        }
        RotationUtils.setRotation(rot, rotationPriority(), MoveFixMode.Silent);
        if (blockData == null) return;
        if (mc.player.isSpectator()) {
            this.setEnable(false);
        }
        if (mode.isMode("Telly")) {
            return;
        }
        if (waitingForEagleSneak) {
            tellyJumpTicks++;
            if (tellyJumpTicks == tellyEagleTick.getValue().intValue() && !mc.options.keyShift.isDown()) {
                mc.options.keyShift.setDown(true);
            }
            if (tellyJumpTicks == tellyEagleTick.getValue().intValue() + keepEagleSneakTick.getValue().intValue()) {
                mc.options.keyShift.setDown(false);
                waitingForEagleSneak = false;
                tellyJumpTicks = 0;
            }
        }
    }

    private static boolean didHitBlockFace(BlockData blockData, Rotation rot) {
        return blockData == null || !ClientRayTraceUtil.didHitBlockFace(rot, blockData.pos(), blockData.facing(), true);
    }

    @EventHandler
    public void onMoveInput(MovementInputEvent event) {
        this.setSuffix(mode.getMode());
        updateJumpInput(event);
        if (mode.isMode("Telly") && eagle.getValue()) {
            event.setSneak(placeCount % 4 == 0);
        }
    }
    @EventHandler
    public void onSlow(PlayerSlowdownEvent event) {
        if (PlayerUtils.onGroundTicks == 1 && testOnGround.getValue() && smoothed.getValue() && !noUptelly.getValue() && safeMode.getValue() && mc.options.keyJump.isDown()) {
            ((dev.southside.mixin.accessors.ClientInputAccessor)mc.player.input).southside$setMoveVector(mc.player.input.getMoveVector().scale(0.2f));
        }
    }
    public boolean doesNotContainBlock(int down) {
        return PlayerUtils.blockRelativeToPlayer(0, -down, 0).defaultBlockState().propagatesSkylightDown();
    }

    public static Vec3 getVec3(BlockPos pos, Direction face) {
        double x = (double) pos.getX() + 0.5;
        double y = (double) pos.getY() + 0.5;
        double z = (double) pos.getZ() + 0.5;
        if (face == Direction.UP || face == Direction.DOWN) {
            x += MathUtils.getRandomInRange(0.3, -0.3);
            z += MathUtils.getRandomInRange(0.3, -0.3);
        } else {
            y += MathUtils.getRandomInRange(0.3, -0.3);
        }
        if (face == Direction.WEST || face == Direction.EAST) {
            z += MathUtils.getRandomInRange(0.3, -0.3);
        }
        if (face == Direction.SOUTH || face == Direction.NORTH) {
            x += MathUtils.getRandomInRange(0.3, -0.3);
        }
        return new Vec3(x, y, z);
    }

    public void getBlock(int switchSlot) {
        for (int i = 9; i < 45; ++i) {
            if (mc.player.getInventory().getItem(i).isStackable()
                    && (mc.screen == null)) {
                ItemStack is = mc.player.getInventory().getItem(i);
                if (is.getItem() instanceof BlockItem block) {
                    if (isValid(block)) {
                        if (36 + switchSlot != i) {
                            InventoryUtil.swap(i, switchSlot);
                        }
                        break;
                    }
                }
            }
        }
    }
    public Rotation getRotation(Vec3 vec, Vec3 eyes) {
        var diffX = vec.x - eyes.x;
        var diffY = vec.y - eyes.y;
        var diffZ = vec.z - eyes.z;

        return new Rotation(
                Mth.wrapDegrees((float) toDegrees(atan2(diffZ, diffX)) - 90.0f),
                Mth.wrapDegrees(((float) -toDegrees(atan2(diffY, sqrt(diffX * diffX + diffZ * diffZ)))))
        );
    }

    private boolean isValid(final Item item) {
        return item instanceof BlockItem && !invalidBlocks.contains(((BlockItem) (item)).getBlock()) && SlotUtils.isGoodForBridging(item);
    }

    private int getHotbarBlockSlot() {
        if (blockSlotMode.isMode("Most Blocks")) {
            return getMostBlocksHotbarSlot();
        }

        int slot = -1;
        for (int i = 0; i <= 8; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (InventoryUtil.isFullBlock(stack) && isValid(stack.getItem())) {
                slot = i;
            }
        }
        return slot;
    }

    private int getMostBlocksHotbarSlot() {
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        int bestSlot = -1;
        int bestCount = -1;

        ItemStack selectedStack = mc.player.getInventory().getItem(selectedSlot);
        if (InventoryUtil.isFullBlock(selectedStack) && isValid(selectedStack.getItem())) {
            bestSlot = selectedSlot;
            bestCount = selectedStack.getCount();
        }

        for (int i = 0; i <= 8; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (InventoryUtil.isFullBlock(stack) && isValid(stack.getItem()) && stack.getCount() > bestCount) {
                bestSlot = i;
                bestCount = stack.getCount();
            }
        }
        return bestSlot;
    }

    private ItemStack getHeldBlockStack() {
        if (mc.player == null) {
            return ItemStack.EMPTY;
        }
        ItemStack main = mc.player.getMainHandItem();
        if (isDisplayBlock(main)) {
            return main;
        }
        ItemStack offhand = mc.player.getOffhandItem();
        if (isDisplayBlock(offhand)) {
            return offhand;
        }
        return ItemStack.EMPTY;
    }

    private boolean isDisplayBlock(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return isValid(stack.getItem());
    }

    private int getBlockCountColor(int count) {
        if (count < 16) {
            return new Color(255, 80, 80).getRGB();
        }
        if (count < 32) {
            return new Color(255, 220, 80).getRGB();
        }
        return Color.WHITE.getRGB();
    }
    private int getBlockCountColor_Black(int count) {
        if (count < 16) {
            return new Color(255, 80, 80).getRGB();
        }
        if (count < 32) {
            return new Color(255, 220, 80).getRGB();
        }
        return Color.BLACK.getRGB();
    }

    public int getBlockCountInventory() {
        int blockCount = 0;
        for (int i = 9; i < 45; ++i) {
            if (mc.player == null) return -1;
            if (mc.player.getInventory().getItem(i).isStackable()) {
                ItemStack is = mc.player.getInventory().getItem(i);
                if (is.getItem() instanceof BlockItem block) {
                    if (isValid(block)) {
                        blockCount += is.getCount();
                    }
                }
            }
        }
        return blockCount;
    }

    public int getBlockCountHotbar() {
        if (mc.player == null) return 0;
        int blockCount = 0;
        for (int i = 0; i <= 8; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof BlockItem blockItem) {
                if (isValid(blockItem)) {
                    blockCount += stack.getCount();
                }
            }
        }

        ItemStack offhandStack = mc.player.getOffhandItem();
        if (!offhandStack.isEmpty() && offhandStack.getItem() instanceof BlockItem offhandBlock) {
            if (isValid(offhandBlock)) {
                blockCount += offhandStack.getCount();
            }
        }

        return blockCount;
    }

    private BlockData getBlockData(BlockPos pos) {
        BlockData data;

        if (getPos(pos) == null) {
            BlockPos blockPos = getBlockPos();
            if (blockPos == null) return null;

            Direction direction = getPlaceSide(blockPos);
            if (direction == null) return null;

            data = new BlockData(blockPos, direction);
        } else {
            data = getPos(pos);
        }

        if (ClientRayTraceUtil.isIgnoredBlock(mc.level.getBlockState(data.pos().relative(data.facing())))) {
            return data;
        }

        return null;
    }

    private Direction getPlaceSide(BlockPos blockPos) {
        List<BlockData> blockData = new ArrayList<>();

        BlockPos pos = new BlockPos((int) floor(mc.player.getX()), (int) floor(mc.player.getY()), (int) floor(mc.player.getZ()));

        if (isAirBlock(blockPos.east()) && !blockPos.east().equals(pos)) {
            blockData.add(new BlockData(blockPos.east(), Direction.EAST));
        }

        if (isAirBlock(blockPos.north()) && !blockPos.north().equals(pos)) {
            blockData.add(new BlockData(blockPos.north(), Direction.NORTH));
        }

        if (isAirBlock(blockPos.south()) && !blockPos.south().equals(pos)) {
            blockData.add(new BlockData(blockPos.south(), Direction.SOUTH));
        }

        if (isAirBlock(blockPos.west()) && !blockPos.west().equals(pos)) {
            blockData.add(new BlockData(blockPos.west(), Direction.WEST));
        }

        if (blockData.isEmpty()) return null;

        blockData.sort(Comparator.comparingDouble(vec3 -> vec3.pos().distSqr(pos)));

        blockData.removeIf(blockData1 -> !ClientRayTraceUtil.isIgnoredBlock(mc.level.getBlockState(blockData1.pos().relative(blockData1.facing()))));

        return blockData.getFirst().facing();
    }


    private BlockPos getBlockPos() {
        BlockPos playerPos = new BlockPos((int) floor(mc.player.getX()), (int) floor(mc.player.getY()), (int) floor(mc.player.getZ()));

        ArrayList<BlockPos> positions = new ArrayList<>();

        Map<BlockPos, Block> searchBlock = searchBlocks(5);
        for (Map.Entry<BlockPos, Block> block : searchBlock.entrySet()) {
            if (isPosSolid(block.getKey())) {
                positions.add(block.getKey());
            }
        }

        positions.removeIf(pos -> pos.getY() >= playerPos.getY());

        if (positions.isEmpty()) return null;

        positions.sort(Comparator.comparingDouble(vec3 -> vec3.distSqr(playerPos)));

        return positions.getFirst();
    }

    public boolean isAirBlock(BlockPos blockPos) {
        return ClientRayTraceUtil.isIgnoredBlock(mc.level.getBlockState(blockPos));
    }

    public float distanceTo(Entity entity, BlockPos pos) {
        float f = (float) (entity.getX() - pos.getX());
        float g = (float) (entity.getY() - pos.getY());
        float h = (float) (entity.getZ() - pos.getZ());
        return Mth.sqrt(f * f + g * g + h * h);
    }

    public Block getBlock(BlockPos pos) {
        return mc.level.getBlockState(pos).getBlock();
    }

    public Map<BlockPos, Block> searchBlocks(int radius) {
        Map<BlockPos, Block> blocks = new HashMap<>();
        Player player = mc.player;
        if (player == null) {
            return blocks;
        }
        for (int x = radius; x >= -radius + 1; x--) {
            for (int y = radius; y >= -radius + 1; y--) {
                for (int z = radius; z >= -radius + 1; z--) {
                    BlockPos blockPos = new BlockPos(player.getBlockX() + x, player.getBlockY() + y, player.getBlockZ() + z);
                    Block block = getBlock(blockPos);
                    if (block == null) {
                        continue;
                    }
                    blocks.put(blockPos, block);
                }
            }
        }
        return blocks;
    }

    public BlockData getPos(BlockPos pos) {
        if (isPosSolid(pos.offset(-1, 0, 0))) {
            return new BlockData(pos.offset(-1, 0, 0), Direction.EAST);
        } else if (isPosSolid(pos.offset(1, 0, 0))) {
            return new BlockData(pos.offset(1, 0, 0), Direction.WEST);
        } else if (isPosSolid(pos.offset(0, 0, 1))) {
            return new BlockData(pos.offset(0, 0, 1), Direction.NORTH);
        } else if (isPosSolid(pos.offset(0, 0, -1))) {
            return new BlockData(pos.offset(0, 0, -1), Direction.SOUTH);
        } else if (isPosSolid(pos.offset(0, -1, 0))) {
            return new BlockData(pos.offset(0, -1, 0), Direction.UP);
        }
        return null;
    }

    public boolean isPosSolid(BlockPos pos) {
        final Block block = mc.level.getBlockState(pos).getBlock();
        // Exclude interactable blocks — right-clicking them opens/closes instead of placing
        if (block instanceof TrapDoorBlock || block instanceof DoorBlock || block instanceof FenceGateBlock) {
            return false;
        }
        return !Arrays.asList(
                Blocks.ANVIL,
                Blocks.AIR,
                Blocks.WATER,
                Blocks.FIRE,
                Blocks.LAVA,
                Blocks.SKELETON_SKULL,
                Blocks.OAK_SIGN,
                Blocks.TRAPPED_CHEST,
                Blocks.CHEST,
                Blocks.ENCHANTING_TABLE,
                Blocks.ENDER_CHEST,
                Blocks.CRAFTING_TABLE,
                Blocks.DAYLIGHT_DETECTOR,
                Blocks.COBWEB,
                Blocks.SHORT_GRASS,
                Blocks.FLOWER_POT,
                Blocks.CHORUS_FLOWER,
                Blocks.SUNFLOWER,
                Blocks.CORNFLOWER,
                Blocks.TORCHFLOWER,
                Blocks.OAK_BUTTON,
                Blocks.ACACIA_BUTTON,
                Blocks.BIRCH_BUTTON,
                Blocks.CRIMSON_BUTTON,
                Blocks.CHERRY_BUTTON,
                Blocks.DARK_OAK_BUTTON,
                Blocks.JUNGLE_BUTTON,
                Blocks.STONE_BUTTON,
                Blocks.WARPED_BUTTON,
                Blocks.SPRUCE_BUTTON,
                Blocks.NOTE_BLOCK,
                Blocks.PLAYER_HEAD
        ).contains(block) && !ClientRayTraceUtil.isIgnoredBlock(mc.level.getBlockState(pos));
    }

    public void rotationAbuse(float step, float targetYaw) {
        double change = RotationUtils.yawDiffDirectly(RotationUtils.getLastRotation().yaw, targetYaw);
        int times = (int) (Math.abs(change) / step);
        float currentYaw = RotationUtils.getLastRotation().yaw;
        for (int i = 0; i < times; i++) {
            float smooth = RotationUtils.smooth((float) change, step);
            currentYaw += smooth;
            RotationUtils.rotation.yaw = currentYaw;
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            PacketOrderManager.rightClicking = true;
        }
        RotationUtils.rotation.yaw = targetYaw;
    }

    record SlotData(int slot, InteractionHand hand) {
        public boolean check() {
            if (mc.player == null) {
                return false;
            }

            if (hand.equals(InteractionHand.OFF_HAND)) {
                var stack = mc.player.getOffhandItem();
                return stack.isEmpty() || !(stack.getItem() instanceof BlockItem);
            }

            return mc.player.getInventory().getItem(slot).isEmpty() || !(mc.player.getInventory().getItem(slot).getItem() instanceof BlockItem);
        }
    }

    @Override
    public int rotationPriority() {
        return Priority.Higher + 3;
    }
}
