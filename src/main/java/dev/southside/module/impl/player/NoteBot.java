package dev.southside.module.impl.player;

import net.minecraft.network.protocol.game.ClientboundBlockChangedAckPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;

import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;

import cc.polyfrost.oneconfig.config.options.impl.Button;
import cc.polyfrost.oneconfig.config.options.impl.Dropdown;
import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.config.core.ConfigUtils;
import com.google.gson.JsonObject;
import dev.southside.Southside;
import dev.southside.event.Stage;
import dev.southside.event.events.MotionEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.manager.PacketOrderManager;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.misc.BlinkUtils;
import dev.southside.utils.notebot.*;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.types.Rotation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Note block playback with confirmed network interactions. */
public final class NoteBot extends Module {
    private static final int MAX_NOTE_RECORDS_PER_TICK = 32768;
    private static final int MAX_LOOKAHEAD_NOTES = 256;
    private static final long SONG_CHANGE_DEBOUNCE_NANOS = 500_000_000L;
    private static final long RESPONSE_TIMEOUT = 5_000_000_000L;
    private static final int ROTATION_PRIORITY = -100;
    private static final String FIRST_SONG = "First available";
    public final Switch autoRefresh = new Switch("Auto Refresh", true);
    public Dropdown songFile = new Dropdown("Song", new String[]{FIRST_SONG}, "Choose a song from Southside-nextgen/notebot", 2, 0);
    public final Button refreshSongs = new Button("Refresh Songs", "Refresh", "Refresh the NBS playlist", 2, this::refreshSongs);
    public final Slider radius = new Slider("Radius", 5, 3, 10, 1);
    public final Switch autoTune = new Switch("Auto Tune", true);
    public final Slider tuneBlocksPerTick = new Slider("Tune Blocks Per Tick", 1, 1, 32, 1);
    public final Switch autoNext = new Switch("Auto Next", false);
    public final Switch lookAt = new Switch("Look At Note Blocks", true);
    public final Switch wallCheck = new Switch("Wall Check", "Skip note blocks obstructed by other blocks", true);
    public final Switch keepTempo = new Switch("Keep Tempo", true);
    public final Switch swing = new Switch("Swing", true);
    public final Slider rotationSpeed = new Slider("Rotation Speed", 120, 10, 365, 5);
    public final Slider maxNotesPerTick = new Slider("Max Notes Per Tick", 1, 1, 1024, 1);

    private final NbsSongLoader loader = new NbsSongLoader();
    private final Set<Packet<?>> pendingWrites = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Integer> unavailableKeys = new HashSet<>();
    private final Map<BlockPos, PendingTuning> pendingTunings = new LinkedHashMap<>();
    private List<String> playlist = List.of();
    private String playlistError = "";
    private long nextPlaylistRefresh;
    private NbsSongLoader.LoadedSong current;
    private Phase phase = Phase.IDLE;
    private String observedSongName = "";
    private long songNameChangedAt;
    private boolean selectionPending;
    private ClientLevel sessionWorld;
    private LocalPlayer sessionPlayer;
    private NoteBlockMapping mapping;
    private NoteBlockMapping.Layout layout;
    private int tuneIndex;
    private int noteCursor;
    private double songPosition;
    private Rotation requestedRotation;
    private long writeDeadline;
    private long nextPrime;
    private boolean synchronizePose;
    private int tuningActionsThisTick;
    private boolean observedWallCheck;

    public NoteBot() {
        super(Category.Player, "NoteBot", "Play NBS songs with nearby note blocks");
        // Playlist controls work while the module is disabled; no world interaction here.
        Southside.INSTANCE.getEventBus().subscribe(new Object() {
            @EventHandler public void tick(TickEvent event) {
                if (event.getState() == Stage.PRE) refreshPlaylist();
            }
        });
    }

    public void refreshSongs() { loader.refreshPlaylist(songDirectory()); }

    @Override public void initPostRunnable() {
        super.initPostRunnable();
        addDependency(keepTempo.getLabel(), lookAt.getLabel());
        addDependency(rotationSpeed.getLabel(), lookAt.getLabel());
        hideIf(tuneBlocksPerTick.getLabel(), () -> lookAt.getValue() || !autoTune.getValue());
    }

    private String selectedSong() {
        String selected = songFile.getCurrentValue();
        return FIRST_SONG.equals(selected) ? "" : selected;
    }

    private void selectSong(String name) {
        String selected = NbsSongLoader.normalizeName(name);
        var choices = new ArrayList<String>();
        choices.add(FIRST_SONG);
        choices.addAll(playlist);
        // A deleted selection remains explicit and reports a load error instead of playing a different song.
        if (!selected.isEmpty() && !choices.contains(selected)) choices.add(selected);
        String[] options = choices.toArray(String[]::new);
        int index = selected.isEmpty() ? 0 : choices.indexOf(selected);
        if (Arrays.equals(songFile.getOptions(), options)) {
            songFile.setValue(index);
            return;
        }
        // Rebuild only NoteBot's Song control through OneConfig's existing factory.
        // The shared Dropdown and ConfigDropdown implementations stay unchanged.
        var previousControl = songFile.basicOption;
        Dropdown replacement = new Dropdown("Song", options, songFile.getDescription(), 2, index);
        if (previousControl != null) {
            previousControl.finishUpAndClose();
            var control = ConfigUtils.getOption2(replacement, songFile.category(), songFile.subcategory());
            for (var category : mod.defaultPage.categories.values()) {
                for (var subcategory : category.subcategories) {
                    int oldIndex = subcategory.options.indexOf(previousControl);
                    if (oldIndex >= 0) subcategory.options.set(oldIndex, control);
                }
            }
            optionNames.put("Song", control);
        }
        songFile = replacement;
    }

    @Override public JsonObject save() {
        JsonObject result = super.save();
        result.addProperty("Song File", selectedSong());
        return result;
    }

    @Override public void load(JsonObject root) {
        JsonObject copy = root.deepCopy();
        JsonObject settings = copy.getAsJsonObject(mod.name);
        if (settings == null) return;
        String selected = settings.has("Song File") ? settings.get("Song File").getAsString() : "";
        if (!settings.has("Song File") && settings.has("Song") && settings.get("Song").isJsonPrimitive()
                && settings.getAsJsonPrimitive("Song").isString()) selected = settings.get("Song").getAsString();
        selectSong(selected);
        settings.addProperty("Song", songFile.getValue());
        super.load(copy);
    }

    private void refreshPlaylist() {
        try {
            List<String> result = loader.pollPlaylist();
            if (result != null) {
                String selected = selectedSong();
                playlist = result;
                selectSong(selected);
                playlistError = "";
            }
        } catch (IOException error) {
            if (!error.toString().equals(playlistError)) sendChatError("NoteBot playlist: " + error.getMessage());
            playlistError = error.toString();
        }
        if (!autoRefresh.getValue() || !(mc.screen instanceof cc.polyfrost.oneconfig.gui.OneConfigGui)) return;
        if (System.nanoTime() >= nextPlaylistRefresh) {
            refreshSongs();
            nextPlaylistRefresh = System.nanoTime() + 1_000_000_000L;
        }
    }

    @Override public void onEnable() {
        NoteBotTransport.setTracking(true);
        observedWallCheck = wallCheck.getValue();
        observedSongName = NbsSongLoader.normalizeName(selectedSong());
        selectionPending = false;
        sessionWorld = mc.level;
        sessionPlayer = mc.player;
        requestLoad(false);
    }

    @Override public void onDisable() {
        NoteBotTransport.setTracking(false);
        loader.cancel();
        selectionPending = false;
        resetSong();
    }

    @EventHandler public void onTick(TickEvent event) {
        if (event.getState() != Stage.PRE) return;
        tuningActionsThisTick = 0;
        if (sessionWorld != mc.level || sessionPlayer != mc.player) {
            sessionWorld = mc.level;
            sessionPlayer = mc.player;
            NoteBotTransport.invalidate();
            resetWorld();
            if (phase != Phase.LOADING && phase != Phase.ERROR) phase = Phase.IDLE;
        }
        long now = System.nanoTime();
        if (!pendingWrites.isEmpty() && now > writeDeadline) {
            Southside.LOGGER.warn("NoteBot timed out waiting for {} packet write(s) during {}", pendingWrites.size(), phase);
            fail("packet was cancelled, replaced or not written; rescan");
            return;
        }
        if (!checkTuningResponses(now)) return;
        // 等待正在发送的调音完成，再按新的墙检设置重新扫描当前歌曲。
        if (current != null && observedWallCheck != wallCheck.getValue() && pendingWrites.isEmpty()
                && pendingTunings.isEmpty()) {
            observedWallCheck = wallCheck.getValue();
            resetWorld();
            phase = Phase.IDLE;
        }
        String selected = NbsSongLoader.normalizeName(selectedSong());
        if (!selected.equalsIgnoreCase(observedSongName)) {
            observedSongName = selected;
            songNameChangedAt = now;
            selectionPending = true;
            loader.cancel();
            resetSong();
        }
        if (selectionPending) {
            if (now - songNameChangedAt < SONG_CHANGE_DEBOUNCE_NANOS) return;
            selectionPending = false;
            requestLoad(false);
        }
        if (phase != Phase.LOADING) return;
        try {
            var loaded = loader.poll();
            if (loaded == null) return;
            current = loaded;
            selectSong(loaded.name());
            observedSongName = loaded.name();
            phase = Phase.IDLE;
            setSuffix(loaded.name());
            sendChat("NoteBot loaded " + loaded.name() + " (" + loaded.song().notes().size() + " notes)");
        } catch (IOException error) { fail(error.getMessage()); }
    }

    private void requestLoad(boolean next) {
        String previous = next && current != null ? current.name() : null;
        resetSong();
        loader.load(songDirectory(), NbsSongLoader.normalizeName(selectedSong()), previous);
        phase = Phase.LOADING;
    }

    @EventHandler(priority = -1000000)
    public void onRotation(RotationEvent event) {
        synchronizePose = false;
        if (current == null || phase == Phase.ERROR || mc.player == null || mc.level == null
                || mc.gameMode == null || mc.getConnection() == null) return;
        var player = mc.player;
        if (player.getAbilities().instabuild || player.isSpectator()) {
            fail("NoteBot requires survival or an adventure map that permits these interactions");
            return;
        }
        if (mc.screen != null || player.containerMenu != player.inventoryMenu
                || mc.gameMode.isDestroying() || player.isUsingItem() || player.isPassenger()
                || player.isDeadOrDying() || mc.options.keyAttack.isDown() || mc.options.keyUse.isDown()
                || PacketOrderManager.rightClicking || PacketOrderManager.swap || BlinkUtils.blinking
                || lookAt.getValue() && (event.isDisableRotation() || !RotationUtils.accepted(ROTATION_PRIORITY))) return;
        if (!player.getMainHandItem().isEmpty()) { fail("NoteBot requires an empty main hand"); return; }
        if (!lookAt.getValue()) requestedRotation = null;
        updatePlayback(player);
        if (lookAt.getValue() && requestedRotation != null) {
            RotationUtils.setRotation(requestedRotation, ROTATION_PRIORITY);
        }
    }

    private void updatePlayback(LocalPlayer player) {
        // Waiting for a write or tuning response must keep the last requested rotation.
        if (!pendingWrites.isEmpty()) return;
        if (lookAt.getValue()) {
            if (NoteBotTransport.position() == null || NoteBotTransport.rotation() == null) {
                synchronizePose = System.nanoTime() >= nextPrime;
                return;
            }
            // The previous written pose must still describe this eye position.
            if (NoteBotTransport.position().distanceToSqr(player.position()) > 1.0E-6) return;
        }
        if (phase == Phase.IDLE) {
            mapping = new NoteBlockMapping(player.blockPosition(), radius.getValue().intValue(),
                    current.neededKeys(), autoTune.getValue(), wallCheck.getValue());
            phase = Phase.PREPARING;
        }
        switch (phase) {
            case PREPARING -> prepareLayout(player);
            case TUNING -> tune(player);
            case PLAYING -> play(player);
            default -> { }
        }
    }

    @EventHandler
    public void onMotion(MotionEvent event) {
        if (event.getPhase() != Stage.PRE || !synchronizePose) return;
        // Upgrade this tick's normal movement packet instead of sending a second movement.
        event.setForceFullPacket(true);
        synchronizePose = false;
        nextPrime = System.nanoTime() + 1_000_000_000L;
    }

    private void prepareLayout(LocalPlayer player) {
        var prepared = mapping.step(player, mc.level);
        if (prepared == null) return;
        mapping = null;
        if (prepared.blocks().isEmpty()) { fail("no reachable note blocks match this song"); return; }
        layout = prepared;
        sendChat("NoteBot mapped " + layout.blocks().size() + "/" + current.neededKeys().size() + " notes");
        if (layout.tuning().isEmpty()) startPlayback(player);
        else { tuneIndex = 0; phase = Phase.TUNING; }
    }

    private boolean checkTuningResponses(long now) {
        var requests = pendingTunings.entrySet().iterator();
        while (requests.hasNext()) {
            var entry = requests.next();
            PendingTuning tuning = entry.getValue();
            if (tuning.stateReceived && tuning.acknowledged) {
                BlockState state = mc.level.getBlockState(entry.getKey());
                if (!state.is(Blocks.NOTE_BLOCK) || state.getValue(NoteBlock.NOTE) != tuning.pitch) {
                    fail("server note pitch differs from the requested pitch; rescan");
                    return false;
                }
                requests.remove();
            } else if (now > tuning.deadline) {
                Southside.LOGGER.warn("NoteBot tuning timed out at {}: pitch={}, sequence={}, stateReceived={}, acknowledged={}",
                        entry.getKey(), tuning.pitch, tuning.sequence, tuning.stateReceived, tuning.acknowledged);
                fail("server did not confirm note block tuning; rescan");
                return false;
            }
        }
        return true;
    }

    private void tune(LocalPlayer player) {
        boolean rotate = lookAt.getValue();
        // Finish a previously concurrent batch before resuming turn-by-turn tuning.
        if (rotate && !pendingTunings.isEmpty()) return;
        int limit = rotate ? 1 : Mth.clamp(tuneBlocksPerTick.getValue().intValue(), 1, 32);
        var tasks = layout.tuning();
        for (int index = tuneIndex; index < tasks.size(); index++) {
            var task = tasks.get(index);
            // Never send another pitch increment until this block's previous one is confirmed.
            if (pendingTunings.containsKey(task.pos())) continue;
            if (!validBlock(task.pos()) || !matchesInstrument(task.pos())) {
                fail("note block layout changed during tuning; rescan");
                return;
            }
            int pitch = mc.level.getBlockState(task.pos()).getValue(NoteBlock.NOTE);
            if (pitch == task.targetPitch()) {
                if (index == tuneIndex) tuneIndex++;
                continue;
            }
            if (tuningActionsThisTick >= limit || pendingTunings.size() >= limit) return;
            BlockHitResult hit = prepareHit(player, task.pos());
            if (hit == null) {
                if (!rotate || !aimAt(player, task.pos())) {
                    fail("note block is obstructed or out of reach; rescan");
                }
                return;
            }
            mc.gameMode.ensureHasSentCarriedItem();
            long deadline = System.nanoTime() + RESPONSE_TIMEOUT;
            PendingTuning tuning = new PendingTuning((pitch + 1) % 25, deadline);
            pendingTunings.put(task.pos(), tuning);
            writeDeadline = deadline;
            mc.gameMode.startPrediction(mc.level, sequence -> {
                tuning.sequence = sequence;
                var packet = new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, hit, sequence);
                pendingWrites.add(packet);
                return packet;
            });
            tuningActionsThisTick++;
            swingHand();
        }
        if (tuneIndex == tasks.size() && pendingTunings.isEmpty()) startPlayback(player);
    }

    @EventHandler public void onWritten(NoteBotTransport.Written event) {
        if (pendingWrites.remove(event.packet()) && !event.success()) fail("packet write failed; rescan");
    }

    @EventHandler public void onApplied(NoteBotTransport.Applied event) {
        if (event.packet() instanceof ClientboundPlayerPositionPacket) {
            resetWorld();
            if (phase != Phase.LOADING && phase != Phase.ERROR) phase = Phase.IDLE;
            return;
        }
        if (pendingTunings.isEmpty()) return;
        if (event.packet() instanceof ClientboundBlockUpdatePacket update) observeTuningState(update.getPos(), update.getBlockState());
        if (event.packet() instanceof ClientboundSectionBlocksUpdatePacket updates) updates.runUpdates(this::observeTuningState);
        if (event.packet() instanceof ClientboundBlockChangedAckPacket response) {
            for (PendingTuning tuning : pendingTunings.values()) {
                if (tuning.sequence >= 0 && response.sequence() >= tuning.sequence) tuning.acknowledged = true;
            }
        }
    }

    private void observeTuningState(BlockPos pos, BlockState state) {
        PendingTuning tuning = pendingTunings.get(pos);
        if (tuning != null) tuning.stateReceived = state.is(Blocks.NOTE_BLOCK) && state.getValue(NoteBlock.NOTE) == tuning.pitch;
    }

    private Rotation sentRotation() { return NoteBotTransport.rotation(); }

    private void play(LocalPlayer player) {
        NbsSong song = current.song();
        boolean keepTime = lookAt.getValue() && keepTempo.getValue();
        // 保节拍只处理本次跨过的时间段，启用时也直接丢弃之前积压的音符。
        if (keepTime) skipNotesThrough(song, songPosition);
        songPosition += song.tempo() / 20.0;
        int targetTick = (int) Math.floor(songPosition);
        int inspected = 0;
        int played = 0;
        int playLimit = maxNotesPerTick.getValue().intValue();
        BlockPos playedBlock = null;
        while (noteCursor < song.notes().size() && inspected++ < MAX_NOTE_RECORDS_PER_TICK && played < playLimit) {
            NbsSong.Note note = song.notes().get(noteCursor);
            if (note.tick() > targetTick) break;
            BlockPos pos = layout.blocks().get(note.key());
            if (pos != null) {
                // 转头模式一 tick 只同步一个朝向；关闭后可按数量上限连续演奏多个盒子。
                if (lookAt.getValue() && playedBlock != null && !playedBlock.equals(pos)) {
                    if (!keepTime) break;
                    noteCursor++;
                    continue;
                }
                // 保节拍时检查同一时间段内其余音符，不被首个尚未瞄准的目标阻塞。
                if (!matchesKey(pos, note.key())) {
                    unavailableKeys.add(note.key());
                    noteCursor++;
                    continue;
                }
                BlockHitResult hit = prepareHit(player, pos);
                if (hit == null) {
                    // 朝向还没同步时按原节拍策略等待或跳过；实际不可用的盒子留到循环结束再重扫。
                    if (lookAt.getValue() && !keepTime && aimAt(player, pos)) return;
                    if (!keepTime || NoteBlockRaycast.target(player, mc.level, pos, wallCheck.getValue()) == null) {
                        unavailableKeys.add(note.key());
                    }
                } else {
                    if (!attackNoteBlock(hit)) {
                        fail("block interaction failed; rescan the note blocks");
                        return;
                    }
                    unavailableKeys.remove(note.key());
                    played++;
                    playedBlock = pos;
                }
            }
            noteCursor++;
        }
        // 达到数量或扫描预算后，本时间段剩余音符也过期，不留到后续 tick 补奏。
        if (keepTime) skipNotesThrough(song, songPosition);
        // 点击使用本 tick 开始时已同步的朝向，后续正常移动包提前瞄准下一音符。
        aimAtNextNote(player);
        // 最后一个音符发出后仍保留本 tick 朝向，下一 tick 再切歌清理旋转。
        if (played == 0 && noteCursor == song.notes().size() && targetTick > song.notes().getLast().tick()) {
            if (autoNext.getValue() && current.playlistSize() > 1) requestLoad(true);
            else if (shouldRescanLayout(player)) {
                resetWorld();
                phase = Phase.IDLE;
            } else startPlayback(player);
        }
    }

    private boolean shouldRescanLayout(LocalPlayer player) {
        for (int key : unavailableKeys) {
            BlockPos pos = layout.blocks().get(key);
            if (!matchesKey(pos, key) || NoteBlockRaycast.target(player, mc.level, pos, wallCheck.getValue()) == null) {
                return true;
            }
        }
        return false;
    }

    private void skipNotesThrough(NbsSong song, double position) {
        // NBS 音符按时间排序，二分跳过积压，避免长和弦或运行中切换选项拖慢热路径。
        int low = noteCursor;
        int high = song.notes().size();
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (song.notes().get(middle).tick() <= position) low = middle + 1;
            else high = middle;
        }
        noteCursor = low;
    }

    // 仅转头模式要求已写入通道的朝向命中；两种模式都使用独立的墙检设置。
    private BlockHitResult prepareHit(LocalPlayer player, BlockPos pos) {
        if (!lookAt.getValue()) return NoteBlockRaycast.target(player, mc.level, pos, wallCheck.getValue());
        Rotation sent = sentRotation();
        BlockHitResult hit = NoteBlockRaycast.hit(player, mc.level, pos, sent, wallCheck.getValue());
        if (hit != null) requestedRotation = sent;
        return hit;
    }

    private void aimAtNextNote(LocalPlayer player) {
        if (!lookAt.getValue()) return;
        var notes = current.song().notes();
        int end = Math.min(notes.size(), noteCursor + MAX_LOOKAHEAD_NOTES);
        for (int i = noteCursor; i < end; i++) {
            int key = notes.get(i).key();
            BlockPos pos = layout.blocks().get(key);
            if (pos != null && matchesKey(pos, key) && aimAt(player, pos)) return;
        }
    }

    private boolean aimAt(LocalPlayer player, BlockPos pos) {
        // 无法预瞄时保留当前旋转，由调用方决定跳过或报错。
        if (!mc.level.getBlockState(pos).is(Blocks.NOTE_BLOCK)
                || !player.isWithinBlockInteractionRange(pos, 0.0)) return false;
        Rotation target = RotationUtils.getRotationBetweenPoints(player.getEyePosition(), Vec3.atCenterOf(pos));
        if (NoteBlockRaycast.hit(player, mc.level, pos, target, wallCheck.getValue()) == null) return false;
        Rotation sent = sentRotation();
        if (sent == null) sent = new Rotation(player.getYRot(), player.getXRot());
        float yaw = Mth.wrapDegrees(target.yaw - sent.yaw);
        float pitch = target.pitch - sent.pitch;
        float step = rotationSpeed.getValue().floatValue();
        requestedRotation = new Rotation(sent.yaw + Mth.clamp(yaw, -step, step),
                sent.pitch + Mth.clamp(pitch, -step, step));
        return true;
    }

    private boolean attackNoteBlock(BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        if (!validBlock(pos) || mc.player.getAbilities().instabuild
                || !mc.player.getMainHandItem().isEmpty()
                || mc.player.blockActionRestricted(mc.level, pos, mc.gameMode.getPlayerMode())
                || mc.level.getBlockState(pos).getDestroyProgress(mc.player, mc.level, pos) >= 1.0F) return false;
        mc.gameMode.ensureHasSentCarriedItem();
        writeDeadline = System.nanoTime() + RESPONSE_TIMEOUT;
        mc.gameMode.startPrediction(mc.level, sequence -> {
            var packet = new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, pos, hit.getDirection(), sequence);
            pendingWrites.add(packet);
            return packet;
        });
        swingHand();
        sendTracked(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK, pos, hit.getDirection()));
        return true;
    }

    private void swingHand() {
        // Keep the protocol swing even when the local hand animation is disabled.
        if (swing.getValue()) mc.player.swing(InteractionHand.MAIN_HAND);
        else sendTracked(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
    }

    private void sendTracked(Packet<?> packet) {
        pendingWrites.add(packet);
        mc.getConnection().send(packet);
    }

    private boolean validBlock(BlockPos pos) {
        return mc.level.getBlockState(pos).is(Blocks.NOTE_BLOCK) && mc.level.getBlockState(pos.above()).isAir()
                && mc.level.getWorldBorder().isWithinBounds(pos) && mc.player.isWithinBlockInteractionRange(pos, 0.0);
    }

    private boolean matchesInstrument(BlockPos pos) {
        for (var entry : layout.blocks().entrySet()) {
            if (entry.getValue().equals(pos)) return NoteBlockMapping.instrument(entry.getKey()) == mc.level.getBlockState(pos).getValue(NoteBlock.INSTRUMENT);
        }
        return false;
    }

    private boolean matchesKey(BlockPos pos, int key) {
        return validBlock(pos) && NoteBlockMapping.instrument(key) == mc.level.getBlockState(pos).getValue(NoteBlock.INSTRUMENT)
                && mc.level.getBlockState(pos).getValue(NoteBlock.NOTE) == (key & 255);
    }

    private void startPlayback(LocalPlayer player) {
        unavailableKeys.clear();
        noteCursor = 0;
        songPosition = -1.0;
        phase = Phase.PLAYING;
        aimAtNextNote(player);
    }

    private void fail(String message) {
        loader.cancel();
        resetWorld();
        phase = Phase.ERROR;
        setSuffix("Error");
        sendChatError("NoteBot: " + message);
    }

    private void resetSong() {
        resetWorld();
        current = null;
        phase = Phase.IDLE;
        setSuffix("");
    }

    private void resetWorld() {
        mapping = null;
        layout = null;
        tuneIndex = 0;
        noteCursor = 0;
        songPosition = -1.0;
        requestedRotation = null;
        synchronizePose = false;
        nextPrime = 0;
        pendingWrites.clear();
        unavailableKeys.clear();
        pendingTunings.clear();
        tuningActionsThisTick = 0;
    }

    private static final class PendingTuning {
        private final int pitch;
        private final long deadline;
        private int sequence = -1;
        private boolean stateReceived;
        private boolean acknowledged;

        private PendingTuning(int pitch, long deadline) {
            this.pitch = pitch;
            this.deadline = deadline;
        }
    }

    public static Path songDirectory() { return Southside.DIRECTORY.toPath().resolve("notebot"); }
    private enum Phase { IDLE, LOADING, PREPARING, TUNING, PLAYING, ERROR }
}
