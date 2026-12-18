package dev.southside.world;

import com.mojang.authlib.GameProfile;
import dev.southside.Southside;
import dev.southside.gui.menu.MenuIslandLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;


import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;

/**
 * The main menu's "join" action: builds the diorama as a real, playable void world.
 *
 * <p>The save lives in a temporary directory that never touches {@code run/saves}, and it is deleted
 * when the world is closed or the game exits, so nothing about the visit is kept on disk.
 */
public final class MenuIslandWorld {
    private static final String LEVEL_NAME = "southside-island";
    /** Diorama y = -1 lands on this world layer, so the grass surface is {@link #SURFACE_Y}. */
    private static final int Y_OFFSET = 65;
    private static final double SURFACE_Y = Y_OFFSET;
    private static final double VISITOR_X = 0.5;
    /** Hip height above the feet is 0.75 blocks; the hips rest exactly on the island's edge. */
    private static final double VISITOR_Y = SURFACE_Y - 0.75;
    private static final double VISITOR_Z = 1.10;
    private static final double SPAWN_X = 0.5;
    private static final double SPAWN_Z = -2.5;

    private static volatile MenuIslandWorld pending;
    private static volatile MenuIslandWorld active;

    private final Path tempDirectory;
    private boolean joinedClientWorld;
    private boolean visitorSpawned;
    private MenuIslandVisitor visitor;

    static {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> onServerStarted(event.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> onServerStopped());
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) onPlayerJoin(player, player.level().getServer());
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> onClientTick(Minecraft.getInstance()));
    }

    private MenuIslandWorld(Path tempDirectory) {
        this.tempDirectory = tempDirectory;
    }

    public static boolean isJoining() {
        return pending != null;
    }

    /** No play connection exists yet to request shutdown when loading is cancelled. */
    public static void stopLoadingOnDisconnect(Minecraft client) {
        if ((pending != null || active != null) && client.level == null) {
            var server = client.getSingleplayerServer();
            if (server != null) server.halt(false);
        }
    }

    /** Creates the throwaway world and hands control to the vanilla loading screen. */
    public static void join(Screen parent) {
        Minecraft client = Minecraft.getInstance();
        if (pending != null || active != null || client.level != null) return;
        try {
            Path directory = Files.createTempDirectory("southside-island-");
            pending = new MenuIslandWorld(directory);
            Southside.LOGGER.info("Opening the menu island world in {}", directory);
            Runtime.getRuntime().addShutdownHook(
                    new Thread(() -> deleteRecursively(directory), "Southside-Island-Cleanup"));
            LevelStorageSource storage = new LevelStorageSource(directory, directory.resolve("backups"),
                    LevelStorageSource.parseValidator(directory.resolve("allowed_symlinks.txt")), DataFixers.getDataFixer());
            WorldOpenFlows loader = new WorldOpenFlows(client, storage);
            LevelSettings levelInfo = new LevelSettings(LEVEL_NAME, GameType.CREATIVE, false, Difficulty.NORMAL, true,
                    new GameRules(FeatureFlagSet.of()), WorldDataConfiguration.DEFAULT);
            WorldOptions options = new WorldOptions(0L, false, false);
            loader.createFreshLevel(LEVEL_NAME, levelInfo, options, MenuIslandWorld::createDimensions, parent);
        } catch (Throwable throwable) {
            MenuIslandWorld failed = pending;
            pending = null;
            Southside.LOGGER.error("Could not open the Southside island world", throwable);
            if (failed != null) failed.discardTempDirectory();
        }
    }

    /** Everything is void except the island, so the diorama can float exactly as it does in the menu. */
    private static WorldDimensions createDimensions(HolderLookup.Provider lookup) {
        Holder.Reference<WorldPreset> flatPreset =
                lookup.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT);
        FlatLevelGeneratorSettings config = new FlatLevelGeneratorSettings(Optional.empty(),
                FlatLevelGeneratorSettings.getDefaultBiome(lookup.lookupOrThrow(Registries.BIOME)), List.of());
        return flatPreset.value().createWorldDimensions().replaceOverworldGenerator(lookup, new FlatLevelSource(config));
    }

    private static void onServerStarted(MinecraftServer server) {
        MenuIslandWorld world = pending;
        if (world == null) return;
        pending = null;
        active = world;
        if (server instanceof dev.southside.mixininterfaces.IntegratedServerSkipSave skipSave) {
            skipSave.southside$setSkipSaveOnShutdown(true);
        }
        ServerLevel overworld = server.overworld();
        buildIsland(overworld);
        overworld.setRespawnData(net.minecraft.world.level.storage.LevelData.RespawnData.of(overworld.dimension(), new BlockPos((int) Math.floor(SPAWN_X), (int) SURFACE_Y, (int) Math.floor(SPAWN_Z)), 0.0F, 0.0F));
        Southside.LOGGER.info("Built the menu island at y={} ({} blocks)",
                Y_OFFSET + 1, MenuIslandLayout.island().size() + MenuIslandLayout.tree().size());
    }

    private static void buildIsland(ServerLevel world) {
        for (MenuIslandLayout.Placement placement : MenuIslandLayout.island()) placeBlock(world, placement);
        for (MenuIslandLayout.Placement placement : MenuIslandLayout.tree()) placeBlock(world, placement);
    }

    private static void placeBlock(ServerLevel world, MenuIslandLayout.Placement placement) {
        BlockState state = placement.state();
        // The decorative leaves are never ticked, but a real world would drop them without this.
        if (state.hasProperty(LeavesBlock.PERSISTENT)) state = state.setValue(LeavesBlock.PERSISTENT, true);
        world.setBlock(placement.pos().offset(0, Y_OFFSET, 0), state, Block.UPDATE_ALL);
    }

    private static void onPlayerJoin(ServerPlayer player, MinecraftServer server) {
        if (active == null) return;
        ServerLevel world = server.overworld();
        if (player.level() != world) return;
        // Spawn looking slightly down at the seated figure so the visitor is the first thing seen.
        player.teleportTo(world, SPAWN_X, SURFACE_Y, SPAWN_Z, Set.<Relative>of(), 0.0F, 22.0F, false);
        Southside.LOGGER.info("Moved {} onto the menu island", player.getName().getString());
    }

    private static void onClientTick(Minecraft client) {
        MenuIslandWorld world = active;
        if (world == null) return;
        if (client.level == null || client.player == null) {
            if (world.joinedClientWorld) leave();
            return;
        }
        world.joinedClientWorld = true;
        if (!world.visitorSpawned) world.spawnVisitor(client);
    }

    private void spawnVisitor(Minecraft client) {
        GameProfile profile = new GameProfile(client.player.getUUID(), client.player.getGameProfile().name());
        MenuIslandVisitor seated = new MenuIslandVisitor(client.level, profile, VISITOR_X, VISITOR_Y, VISITOR_Z, 0.0F);
        client.level.addEntity(seated);
        if (client.level.getEntity(seated.getId()) == null) {
            Southside.LOGGER.warn("The client world refused the menu visitor entity");
            return;
        }
        this.visitor = seated;
        this.visitorSpawned = true;
        Southside.LOGGER.info("Seated the menu visitor at {}, {}, {}", VISITOR_X, VISITOR_Y, VISITOR_Z);
    }

    private static void leave() {
        MenuIslandWorld world = active;
        if (world == null) return;
        if (world.visitor != null) {
            world.visitor.despawn();
            world.visitor = null;
        }
        world.joinedClientWorld = false;
        world.visitorSpawned = false;
        active = null;
        pending = null;
        world.discardTempDirectory();
    }

    private static void onServerStopped() {
        MenuIslandWorld wasActive = active;
        MenuIslandWorld wasPending = pending;
        active = null;
        pending = null;
        if (wasActive != null) {
            wasActive.joinedClientWorld = false;
            wasActive.visitor = null;
            wasActive.visitorSpawned = false;
            wasActive.discardTempDirectory();
        }
        if (wasPending != null) {
            wasPending.discardTempDirectory();
        }
    }

    private void discardTempDirectory() {
        Path directory = this.tempDirectory;
        Thread thread = new Thread(() -> {
            deleteRecursively(directory);
            if (!Files.exists(directory)) {
                Southside.LOGGER.info("Removed temporary island world at {}", directory);
            }
        }, "Southside-Island-Cleanup");
        thread.setDaemon(true);
        thread.start();
    }

    private static void deleteRecursively(Path directory) {
        for (int attempt = 0; attempt < 6; attempt++) {
            if (!Files.exists(directory)) return;
            try (Stream<Path> paths = Files.walk(directory)) {
                paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                        // Retried below while the server may still be releasing the session lock.
                    }
                });
            } catch (IOException ignored) {
                // Same as above.
            }
            if (!Files.exists(directory)) return;
            try {
                Thread.sleep(200L);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        Southside.LOGGER.warn("Could not fully remove the temporary island world at {}", directory);
    }
}
