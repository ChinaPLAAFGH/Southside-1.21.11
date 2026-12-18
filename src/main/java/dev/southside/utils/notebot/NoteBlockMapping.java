package dev.southside.utils.notebot;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.phys.Vec3;

// 沿用 packageClient（CC0）的分帧扫描和匹配算法，只产出映射与调音计划，不执行交互。
public final class NoteBlockMapping {
    private static final int SCAN_BLOCKS_PER_TICK = 256;
    private static final int MAPPING_COMPARISONS_PER_TICK = 2048;
    private static final NoteBlockInstrument[] INSTRUMENT_MAP = {
            NoteBlockInstrument.HARP,
            NoteBlockInstrument.BASS,
            NoteBlockInstrument.BASEDRUM,
            NoteBlockInstrument.SNARE,
            NoteBlockInstrument.HAT,
            NoteBlockInstrument.GUITAR,
            NoteBlockInstrument.FLUTE,
            NoteBlockInstrument.BELL,
            NoteBlockInstrument.CHIME,
            NoteBlockInstrument.XYLOPHONE,
            NoteBlockInstrument.IRON_XYLOPHONE,
            NoteBlockInstrument.COW_BELL,
            NoteBlockInstrument.DIDGERIDOO,
            NoteBlockInstrument.BIT,
            NoteBlockInstrument.BANJO,
            NoteBlockInstrument.PLING
    };

    private final List<Integer> neededKeys;
    private final boolean autoTune;
    private final boolean wallCheck;
    private final Map<Integer, BlockPos> noteBlockMap = new HashMap<>();
    private final List<TuneTask> tuneTasks = new ArrayList<>();
    private ScanCursor scanCursor;
    private MappingCursor mappingCursor;

    public NoteBlockMapping(BlockPos center, int radius, List<Integer> neededKeys, boolean autoTune, boolean wallCheck) {
        this.neededKeys = List.copyOf(neededKeys);
        this.autoTune = autoTune;
        this.wallCheck = wallCheck;
        scanCursor = new ScanCursor(center.immutable(), radius);
    }

    // 每次调用只消耗一帧预算；完成前返回 null，完成后交付不可变结果。
    public Layout step(LocalPlayer player, ClientLevel level) {
        if (scanCursor != null) {
            processScan(player, level);
            return null;
        }
        return processMapping();
    }

    private void processScan(LocalPlayer player, ClientLevel level) {
        int processed = 0;
        while (processed++ < SCAN_BLOCKS_PER_TICK && scanCursor.hasNext()) {
            BlockPos pos = scanCursor.next();
            BlockState state = level.getBlockState(pos);
            if (!state.is(Blocks.NOTE_BLOCK)
                    || !player.isWithinBlockInteractionRange(pos, 0.0)
                    || !level.getBlockState(pos.above()).isAir()) {
                continue;
            }
            if (NoteBlockRaycast.target(player, level, pos, wallCheck) == null) continue;

            NoteBlockInstrument instrument = state.getValue(NoteBlock.INSTRUMENT);
            int pitch = state.getValue(NoteBlock.NOTE);
            double distance = player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos));
            scanCursor.availableBlocks
                    .computeIfAbsent(instrument, ignored -> new ArrayList<>())
                    .add(new NearbyNoteBlock(pos, pitch, distance));
        }

        if (!scanCursor.hasNext()) {
            mappingCursor = new MappingCursor(neededKeys, scanCursor.availableBlocks);
            scanCursor = null;
        }
    }

    private Layout processMapping() {
        int comparisons = 0;
        while (comparisons++ < MAPPING_COMPARISONS_PER_TICK && mappingCursor.hasTargets()) {
            int key = mappingCursor.currentKey();
            List<NearbyNoteBlock> candidates = mappingCursor.currentCandidates();

            if (mappingCursor.candidateIndex < candidates.size()) {
                NearbyNoteBlock candidate = candidates.get(mappingCursor.candidateIndex++);
                if (mappingCursor.used.contains(candidate.pos())) continue;

                int clicks = (notePitch(key) - candidate.pitch() + 25) % 25;
                if (!autoTune && clicks != 0) continue;
                if (mappingCursor.isBetterCandidate(candidate, clicks)) {
                    mappingCursor.best = candidate;
                    mappingCursor.bestClicks = clicks;
                }
                continue;
            }

            if (mappingCursor.best != null) {
                noteBlockMap.put(key, mappingCursor.best.pos());
                mappingCursor.used.add(mappingCursor.best.pos());
                if (autoTune && mappingCursor.bestClicks > 0) {
                    tuneTasks.add(new TuneTask(mappingCursor.best.pos(), mappingCursor.bestClicks, notePitch(key)));
                }
            }
            mappingCursor.nextTarget();
        }

        if (mappingCursor.hasTargets()) return null;
        return new Layout(noteBlockMap, tuneTasks);
    }

    public static NoteBlockInstrument instrument(int key) { return INSTRUMENT_MAP[noteInstrument(key)]; }

    private static int noteInstrument(int key) { return key >>> 8; }
    private static int notePitch(int key) { return key & 0xFF; }

    public record TuneTask(BlockPos pos, int clicks, int targetPitch) { }

    public record Layout(Map<Integer, BlockPos> blocks, List<TuneTask> tuning) {
        public Layout {
            blocks = Map.copyOf(blocks);
            tuning = List.copyOf(tuning);
        }
    }

    private record NearbyNoteBlock(BlockPos pos, int pitch, double distanceSqr) { }

    private static final class ScanCursor {
        private final BlockPos center;
        private final int radius;
        private final int side;
        private final int total;
        private final Map<NoteBlockInstrument, List<NearbyNoteBlock>> availableBlocks =
                new EnumMap<>(NoteBlockInstrument.class);
        private int index;

        private ScanCursor(BlockPos center, int radius) {
            this.center = center;
            this.radius = radius;
            side = radius * 2 + 1;
            total = side * side * side;
        }

        private boolean hasNext() {
            return index < total;
        }

        private BlockPos next() {
            int value = index++;
            int x = value % side - radius;
            int y = value / side % side - radius;
            int z = value / (side * side) - radius;
            return center.offset(x, y, z);
        }
    }

    private static final class MappingCursor {
        private final List<Integer> targetKeys;
        private final Map<NoteBlockInstrument, List<NearbyNoteBlock>> availableBlocks;
        private final Set<BlockPos> used = new HashSet<>();
        private int targetIndex;
        private int candidateIndex;
        private NearbyNoteBlock best;
        private int bestClicks = Integer.MAX_VALUE;

        private MappingCursor(List<Integer> targetKeys,
                              Map<NoteBlockInstrument, List<NearbyNoteBlock>> availableBlocks) {
            this.targetKeys = targetKeys;
            this.availableBlocks = availableBlocks;
        }

        private boolean hasTargets() {
            return targetIndex < targetKeys.size();
        }

        private int currentKey() {
            return targetKeys.get(targetIndex);
        }

        private List<NearbyNoteBlock> currentCandidates() {
            NoteBlockInstrument instrument = INSTRUMENT_MAP[noteInstrument(currentKey())];
            return availableBlocks.getOrDefault(instrument, List.of());
        }

        private boolean isBetterCandidate(NearbyNoteBlock candidate, int clicks) {
            if (best == null || clicks < bestClicks) return true;
            if (clicks > bestClicks) return false;
            int distanceComparison = Double.compare(candidate.distanceSqr(), best.distanceSqr());
            if (distanceComparison != 0) return distanceComparison < 0;
            return Long.compare(candidate.pos().asLong(), best.pos().asLong()) < 0;
        }

        private void nextTarget() {
            targetIndex++;
            candidateIndex = 0;
            best = null;
            bestClicks = Integer.MAX_VALUE;
        }
    }
}
