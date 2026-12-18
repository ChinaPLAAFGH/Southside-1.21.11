package dev.southside.module.impl.misc;

import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.event.Stage;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.AutoReport;
import dev.southside.utils.ChatUtils;
import dev.southside.utils.OwnBedTracker;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class BedwarsHelper extends Module {
    private static final int PROTECTION_RADIUS = 3;
    private static final double INTRUDER_DISTANCE = 16.0;

    public final Switch debug = new Switch("Debug", false);
    public final Switch autoINC = new Switch("AutoINC", false);
    public final Switch antiBreakBed = new Switch("AntiBreakBed", false);

    private final Set<String> reportedIntruders = new HashSet<>();
    private final Set<String> reportedBedBreakers = new HashSet<>();

    public BedwarsHelper() {
        super(Category.Misc, "BedwarsHelper", "Bedwars helper");
    }

    private Set<BlockPos> getProtectedPositions(BlockPos position) {
        Set<BlockPos> protectedPositions = new LinkedHashSet<>();
        BlockState state = mc.level.getBlockState(position);
        if (!(state.getBlock() instanceof BedBlock)) {
            return protectedPositions;
        }
        BlockPos head;
        BlockPos foot;
        if (state.getValue(BedBlock.PART) == BedPart.HEAD) {
            head = position;
            foot = position.relative(state.getValue(BedBlock.FACING).getOpposite());
        } else {
            foot = position;
            head = position.relative(state.getValue(BedBlock.FACING));
        }
        List<BlockPos> bedParts = List.of(head.immutable(), foot.immutable());
        for (BlockPos bedPart : bedParts) {
            protectedPositions.add(bedPart.above());
            for (int x = -PROTECTION_RADIUS; x <= PROTECTION_RADIUS; x++) {
                for (int z = -PROTECTION_RADIUS; z <= PROTECTION_RADIUS; z++) {
                    if (x == 0 && z == 0) {
                        continue;
                    }
                    BlockPos neighbor = bedPart.offset(x, 0, z);
                    if (!bedParts.contains(neighbor)) {
                        protectedPositions.add(neighbor);
                    }
                }
            }
        }
        protectedPositions.removeIf(block -> mc.level.getBlockState(block).isAir());
        return protectedPositions;
    }

    private BlockPos getLookedAtBlock(Player player) {
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getViewVector(1.0F).scale(4.5));
        BlockHitResult hit = mc.level.clip(new ClipContext(
                start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    private boolean isPlayerAwayFrom(BlockPos bed, String name) {
        Player player = mc.level.players().stream()
                .filter(candidate -> candidate.getGameProfile().name().equals(name))
                .findFirst().orElse(null);
        return player == null || !player.blockPosition().closerThan(bed, INTRUDER_DISTANCE);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (event.getState() != Stage.PRE || mc.player == null || mc.level == null
                || mc.getConnection() == null || !OwnBedTracker.INSTANCE.isTracking()) {
            return;
        }
        BlockPos bed = OwnBedTracker.INSTANCE.getBedPos();
        if (bed == null) {
            return;
        }
        if (autoINC.getValue()) {
            reportIntruders(bed);
        }
        if (antiBreakBed.getValue()) {
            reportBedBreakers(getProtectedPositions(bed));
        }
    }

    private void reportIntruders(BlockPos bed) {
        for (Player player : mc.level.players()) {
            if (player == mc.player || Teams.isTeammate(player)
                    || !player.blockPosition().closerThan(bed, INTRUDER_DISTANCE)) {
                continue;
            }
            String name = player.getGameProfile().name();
            if (reportedIntruders.add(name)) {
                mc.getConnection().sendChat("inc! " + name + " 来我们家了!");
                if (debug.getValue()) {
                    ChatUtils.info("[AutoINC] " + name + " entered bed range");
                }
            }
        }
        reportedIntruders.removeIf(name -> isPlayerAwayFrom(bed, name));
    }

    private void reportBedBreakers(Set<BlockPos> protectedPositions) {
        for (Player player : mc.level.players()) {
            if (player == mc.player || Teams.isTeammate(player) || !player.swinging) {
                continue;
            }
            String name = player.getGameProfile().name();
            if (reportedBedBreakers.contains(name)) {
                continue;
            }
            BlockPos target = getLookedAtBlock(player);
            if (target != null && protectedPositions.contains(target)) {
                reportedBedBreakers.add(name);
                if (debug.getValue()) {
                    ChatUtils.info("[AntiBreakBed] " + name + " is breaking bed protection at "
                            + target.toShortString() + ", reporting...");
                }
                AutoReport.startReport(name);
            }
        }
    }

    @Override
    public void onDisable() {
        reportedIntruders.clear();
        reportedBedBreakers.clear();
    }

    @EventHandler
    public void onSetWorld(SetWorldEvent event) {
        reportedIntruders.clear();
        reportedBedBreakers.clear();
    }
}
