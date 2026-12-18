package dev.southside.utils.path;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public class BlockPathFinder {
   public static final int[][] moveOffsets = new int[][]{
      {1, 0, 0},
      {-1, 0, 0},
      {0, 0, 1},
      {0, 0, -1},
      {1, 0, 1},
      {1, 0, -1},
      {-1, 0, 1},
      {-1, 0, -1},
      {0, 1, 0},
      {1, 1, 0},
      {-1, 1, 0},
      {0, 1, 1},
      {0, 1, -1},
      {1, 1, 1},
      {1, 1, -1},
      {-1, 1, 1},
      {-1, 1, -1},
      {0, -1, 0},
      {1, -1, 0},
      {-1, -1, 0},
      {0, -1, 1},
      {0, -1, -1},
      {1, -1, 1},
      {1, -1, -1},
      {-1, -1, 1},
      {-1, -1, -1}
   };
   public static final double diagonalCost = Math.sqrt(2.0);
   public static final double diagonal3dCost = Math.sqrt(3.0);

   public static double distance(BlockPos from, BlockPos to) {
      double dx = from.getX() - to.getX();
      double dy = from.getY() - to.getY();
      double dz = from.getZ() - to.getZ();
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   public static BlockPos findNearbySafePosition(
      Level world, BlockPos origin, PathfinderSettings settings, ChunkLoadCache chunks, int range
   ) {
      if (isSafePosition(world, origin, settings, chunks)) {
         return origin;
      }
      for (int distance = 1; distance <= range; distance++) {
         BlockPos above = origin.above(distance);
         if (isSafePosition(world, above, settings, chunks)) {
            return above;
         }
         BlockPos below = origin.below(distance);
         if (isSafePosition(world, below, settings, chunks)) {
            return below;
         }
      }
      return null;
   }

   private static boolean isSafePosition(Level world, BlockPos position, PathfinderSettings settings, ChunkLoadCache chunks) {
      return (!settings.requireLoadedChunks || chunks.isLoaded(new ChunkPos(position)) || settings.allowUnloadedChunks)
         && hasClearance(world, position, settings)
         && isSupported(world, position)
         && (!settings.avoidHazards || !isDangerousBlock(world, position));
   }

   public static boolean isDangerousBlock(Level world, BlockPos position) {
      BlockState state = world.getBlockState(position);
      Fluid fluid = state.getFluidState().getType();
      return fluid == Fluids.LAVA
         || state.is(Blocks.FIRE)
         || state.is(Blocks.SOUL_FIRE)
         || state.is(Blocks.CACTUS)
         || state.is(Blocks.SWEET_BERRY_BUSH)
         || state.is(Blocks.MAGMA_BLOCK);
   }

   public static boolean isDiagonalMoveValid(
      Level world, BlockPos origin, int[] offset, PathfinderSettings settings, ChunkLoadCache chunks
   ) {
      int dx = offset[0];
      int dy = offset[1];
      int dz = offset[2];
      if (Math.abs(dx) + Math.abs(dz) >= 2) {
         BlockPos alongX = origin.offset(dx, 0, 0);
         BlockPos alongZ = origin.offset(0, 0, dz);
         ChunkPos xChunk = new ChunkPos(alongX);
         ChunkPos zChunk = new ChunkPos(alongZ);
         if (!settings.requireLoadedChunks || chunks.isLoaded(xChunk) && chunks.isLoaded(zChunk)) {
            if (!hasClearance(world, alongX, settings) || !hasClearance(world, alongZ, settings)) {
               return false;
            }

            if (dy == 0 && !isSupported(world, alongX) && !isSupported(world, alongZ)) {
               return false;
            }
         } else if (!settings.allowUnloadedChunks) {
            return false;
         }
      }

      if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) >= 3) {
         BlockPos alongXY = origin.offset(dx, dy, 0);
         BlockPos alongYZ = origin.offset(0, dy, dz);
         BlockPos alongXZ = origin.offset(dx, 0, dz);
         if (settings.requireLoadedChunks
            && (!chunks.isLoaded(new ChunkPos(alongXY)) || !chunks.isLoaded(new ChunkPos(alongYZ)) || !chunks.isLoaded(new ChunkPos(alongXZ)))
            && !settings.allowUnloadedChunks) {
            return false;
         }

         if (!hasClearance(world, alongXY, settings) || !hasClearance(world, alongYZ, settings) || !hasClearance(world, alongXZ, settings)) {
            return false;
         }
      }

      return true;
   }

   public static PathMovementType classifyMove(
      Level world, BlockPos from, BlockPos to, PathfinderSettings settings, ChunkLoadCache chunks
   ) {
      ChunkPos destinationChunk = new ChunkPos(to);
      if (!chunks.isLoaded(destinationChunk) && !settings.allowUnloadedChunks) {
         return PathMovementType.INVALID;
      }

      boolean unloaded = !chunks.isLoaded(destinationChunk);
      int heightChange = to.getY() - from.getY();
      if (!unloaded) {
         if (!hasClearance(world, to, settings)) {
            return PathMovementType.INVALID;
         }
         if (settings.avoidHazards && isDangerousBlock(world, to)) {
            return PathMovementType.INVALID;
         }
      }

      BlockState state = unloaded ? Blocks.AIR.defaultBlockState() : world.getBlockState(to);
      boolean swimming = state.getFluidState().is(FluidTags.WATER) || state.getFluidState().isSource();
      boolean climbable = settings.allowLadder && !unloaded && isClimbable(world, to);
      if (swimming) {
         if (!settings.allowSwim) {
            return PathMovementType.INVALID;
         }
         if (!unloaded) {
            int waterDepth = getWaterDepth(world, to, settings.maxSwimDepth + 1);
            if (waterDepth > settings.maxSwimDepth) {
               return PathMovementType.INVALID;
            }
         }
         return PathMovementType.SWIM;
      }

      boolean supported = unloaded || isSupported(world, to);
      if (!supported && !climbable) {
         return PathMovementType.INVALID;
      }
      if (heightChange > 0) {
         if (heightChange > settings.maxJumpHeight) {
            return climbable ? PathMovementType.LADDER : PathMovementType.INVALID;
         }
         return !unloaded && !hasClearance(world, to, settings) ? PathMovementType.INVALID : PathMovementType.JUMP;
      }
      if (heightChange < 0) {
         if (Math.abs(heightChange) > settings.maxFallDistance) {
            return PathMovementType.INVALID;
         }
         return !unloaded && !hasClearance(world, to, settings) ? PathMovementType.INVALID : PathMovementType.FALL;
      }
      return PathMovementType.WALK;
   }

   public static double chunkDistance(ChunkPos from, ChunkPos to) {
      int dx = from.x - to.x;
      int dz = from.z - to.z;
      return Math.sqrt(dx * dx + dz * dz);
   }

   public static double getMoveCost(int[] offset) {
      int axisDistance = Math.abs(offset[0]) + Math.abs(offset[1]) + Math.abs(offset[2]);
      if (axisDistance == 1) {
         return 1.0;
      } else {
         return axisDistance == 2 ? diagonalCost : diagonal3dCost;
      }
   }

   public static boolean isSupported(Level world, BlockPos position) {
      BlockState support = world.getBlockState(position.below());
      return (support.isRedstoneConductor(world, position.below()) || support.getFluidState().is(FluidTags.WATER) || isClimbable(world, position.below()));
   }

   public static PathResult searchPath(
      Level world, BlockPos start, BlockPos target, PathfinderSettings settings,
      ChunkLoadCache chunks, AtomicBoolean cancelled
   ) {
      PriorityQueue<AStarNode> openNodes = new PriorityQueue<>(Comparator.comparingDouble((AStarNode node) -> node.fCost));
      HashMap<BlockPos, AStarNode> nodesByPosition = new HashMap<>();
      HashSet<BlockPos> closedPositions = new HashSet<>();
      AStarNode startNode = new AStarNode(start);
      startNode.gCost = 0.0;
      startNode.hCost = distance(start, target);
      startNode.fCost = startNode.hCost;
      openNodes.add(startNode);
      nodesByPosition.put(start, startNode);

      AStarNode closestNode = startNode;
      double closestDistance = startNode.hCost;
      int iterations = 0;
      while (!openNodes.isEmpty() && iterations++ < settings.maxSearchIterations) {
         if (cancelled.get()) {
            return new PathResult(reconstructPath(closestNode), false, closestNode.blockPos, iterations);
         }

         AStarNode current = openNodes.poll();
         if (current.hCost < closestDistance) {
            closestDistance = current.hCost;
            closestNode = current;
         }
         if (current.blockPos.equals(target)) {
            return new PathResult(reconstructPath(current), true, target, iterations);
         }

         closedPositions.add(current.blockPos);
         ChunkPos currentChunk = new ChunkPos(current.blockPos);
         if (settings.requireLoadedChunks && !chunks.isLoaded(currentChunk) && !settings.allowUnloadedChunks) {
            continue;
         }

         for (int[] offset : moveOffsets) {
            BlockPos neighborPosition = current.blockPos.offset(offset[0], offset[1], offset[2]);
            if (closedPositions.contains(neighborPosition)) {
               continue;
            }
            ChunkPos neighborChunk = new ChunkPos(neighborPosition);
            if (settings.requireLoadedChunks && !chunks.isLoaded(neighborChunk) && !settings.allowUnloadedChunks) {
               continue;
            }

            PathMovementType movement = classifyMove(world, current.blockPos, neighborPosition, settings, chunks);
            if (movement == PathMovementType.INVALID || !isDiagonalMoveValid(world, current.blockPos, offset, settings, chunks)) {
               continue;
            }

            double moveCost = getMoveCost(offset);
            if (!chunks.isLoaded(neighborChunk) && settings.allowUnloadedChunks) {
               moveCost += settings.unloadedChunkPenalty;
            }
            if (movement == PathMovementType.JUMP) {
               moveCost *= 1.4;
            } else if (movement == PathMovementType.FALL) {
               moveCost *= 1.2;
            } else if (movement == PathMovementType.SWIM) {
               moveCost *= 1.8;
            } else if (movement == PathMovementType.LADDER) {
               moveCost *= 1.5;
            }

            double tentativeCost = current.gCost + moveCost;
            AStarNode neighbor = nodesByPosition.get(neighborPosition);
            if (neighbor == null) {
               neighbor = new AStarNode(neighborPosition);
               nodesByPosition.put(neighborPosition, neighbor);
            }
            if (tentativeCost >= neighbor.gCost) {
               continue;
            }
            neighbor.gCost = tentativeCost;
            neighbor.hCost = distance(neighborPosition, target);
            neighbor.fCost = neighbor.gCost + neighbor.hCost;
            neighbor.parent = current;
            if (!openNodes.contains(neighbor)) {
               openNodes.add(neighbor);
            }
         }
      }
      return new PathResult(reconstructPath(closestNode), false, closestNode.blockPos, iterations);
   }

   public static BlockPos findNearestReachablePosition(
      Level world, BlockPos origin, PathfinderSettings settings, ChunkLoadCache chunks, int radius
   ) {
      ArrayDeque<BlockPos> pending = new ArrayDeque<>();
      HashSet<BlockPos> visited = new HashSet<>();
      pending.add(origin);
      visited.add(origin);
      int iterations = 0;

      while (!pending.isEmpty() && iterations++ < radius * radius * 20) {
         BlockPos current = pending.poll();
         if (isSafePosition(world, current, settings, chunks)) {
            return current;
         }

         for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
               for (int dz = -1; dz <= 1; dz++) {
                  if (dx != 0 || dy != 0 || dz != 0) {
                     BlockPos neighbor = current.offset(dx, dy, dz);
                     if (visited.add(neighbor)) {
                        pending.add(neighbor);
                     }
                  }
               }
            }
         }
      }

      return origin;
   }

   public static boolean hasClearance(Level world, BlockPos position, PathfinderSettings settings) {
      int height = (int)Math.ceil(settings.entityHeight);

      for (int offsetY = 0; offsetY < height; offsetY++) {
         BlockPos occupiedPosition = position.above(offsetY);
         BlockState state = world.getBlockState(occupiedPosition);
         if (!state.isAir() && !state.getFluidState().isSource() && !state.getCollisionShape(world, occupiedPosition).isEmpty()) {
            return false;
         }
      }

      return true;
   }

   public static int getWaterDepth(Level world, BlockPos position, int maxDepth) {
      int depth = 0;
      BlockPos current = position;

      for (int step = 0; step < maxDepth; step++) {
         BlockState state = world.getBlockState(current);
         if (!state.getFluidState().is(FluidTags.WATER) && !state.getFluidState().isSource()) {
            break;
         }

         depth++;
         current = current.below();
      }

      return depth;
   }

   public static boolean isClimbable(Level world, BlockPos position) {
      BlockState state = world.getBlockState(position);
      return (state.is(Blocks.LADDER) || state.is(Blocks.VINE) || state.is(Blocks.SCAFFOLDING));
   }

   public static List<BlockPos> reconstructPath(AStarNode end) {
      List<BlockPos> path = new ArrayList<>();
      for (AStarNode node = end; node != null; node = node.parent) {
         path.add(node.blockPos);
      }
      Collections.reverse(path);
      return path;
   }

   public static PathResult findPath(Level world, BlockPos start, BlockPos target, PathfinderSettings settings) {
      PathfinderSettings activeSettings = settings == null ? new PathfinderSettings() : settings;
      ChunkLoadCache chunks = new ChunkLoadCache(world);
      AtomicBoolean cancelled = new AtomicBoolean(false);
      PathResult result = searchPath(world, start, target, activeSettings, chunks, cancelled);
      if (result == null) {
         return new PathResult(Collections.emptyList(), false, start, 0);
      }
      if (result.reachedTarget && result.endPos.equals(target)) {
         return result;
      }

      BlockPos fallback = findNearestReachablePosition(
         world, target, activeSettings, chunks, Math.max(6, activeSettings.nearestSearchRadius)
      );
      if (fallback != null && !fallback.equals(target)) {
         PathResult fallbackResult = searchPath(world, start, fallback, activeSettings, chunks, cancelled);
         if (fallbackResult != null && !fallbackResult.blockPath.isEmpty()) {
            return new PathResult(fallbackResult.blockPath, false, fallbackResult.endPos, fallbackResult.iterations);
         }
      }
      return result;
   }

   public static class AStarNode {
      public BlockPos blockPos;
      public AStarNode parent;
      public double gCost = Double.MAX_VALUE;
      public double hCost;
      public double fCost;

      AStarNode(BlockPos blockPos) {
         this.blockPos = blockPos;
      }
   }

   public static class AsyncPathfinder {
      public final ExecutorService executorService = Executors.newSingleThreadExecutor(AsyncPathfinder::newWorkerThread);
      public Future<?> future;
      public final AtomicBoolean cancelled = new AtomicBoolean(false);
      public PathResult result;

      public void computePath(PathfinderSettings settings, Level world, BlockPos start, BlockPos target, PathCallback callback) {
         try {
            PathfinderSettings activeSettings = settings == null ? new PathfinderSettings() : settings;
            ChunkLoadCache chunks = new ChunkLoadCache(world);
            AtomicBoolean cancellation = this.cancelled;
            PathResult computed = searchPath(world, start, target, activeSettings, chunks, cancellation);
            if (!computed.reachedTarget) {
               BlockPos fallback = findNearestReachablePosition(
                  world, target, activeSettings, chunks, Math.max(6, activeSettings.nearestSearchRadius)
               );
               if (!fallback.equals(target)) {
                  PathResult fallbackResult = searchPath(world, start, fallback, activeSettings, chunks, cancellation);
                  if (!fallbackResult.blockPath.isEmpty()) {
                     computed = new PathResult(fallbackResult.blockPath, false, fallbackResult.endPos, fallbackResult.iterations);
                  }
               }
            }

            this.result = computed;
            if (!this.cancelled.get() && callback != null) {
               callback.onComplete();
            }
         } catch (Exception exception) {
            if (callback != null) {
               callback.onError();
            }
         }
      }

      public void shutdown() {
         this.executorService.shutdownNow();
      }

      public static Thread newWorkerThread(Runnable task) {
         Thread thread = new Thread(task, "Pathfinder-Thread");
         thread.setDaemon(true);
         return thread;
      }

      public void cancel() {
         this.cancelled.set(true);
         if (this.future != null) {
            this.future.cancel(true);
         }
      }

      public PathResult getResult() {
         return this.result;
      }

      public void startPathfinding(Level world, BlockPos start, BlockPos target, PathfinderSettings settings, PathCallback callback) {
         this.cancelled.set(false);
         this.future = this.executorService.submit(() -> this.computePath(settings, world, start, target, callback));
      }

      public boolean isCancelled() {
         return this.cancelled.get();
      }
   }

   public static class ChunkLoadCache {
      public final Level world;
      public final Map<ChunkPos, Boolean> loadedChunks = new ConcurrentHashMap<>();

      public boolean isLoaded(ChunkPos chunkPos) {
         return this.loadedChunks.computeIfAbsent(chunkPos, this::computeLoaded);
      }

      public Boolean computeLoaded(ChunkPos position) {
         ChunkAccess chunk = this.world.getChunk(position.x, position.z, ChunkStatus.FULL, false);
         return chunk != null;
      }

      public ChunkLoadCache(Level world) {
         this.world = world;
      }
   }

   public interface PathCallback {
      void onError();

      void onComplete();
   }

   public enum PathMovementType {
      WALK,
      JUMP,
      FALL,
      SWIM,
      LADDER,
      INVALID
   }

   public static class PathResult {
      public final List<BlockPos> blockPath;
      public final boolean reachedTarget;
      public final BlockPos endPos;
      public final int iterations;

      public PathResult(List<BlockPos> path, boolean reachedTarget, BlockPos endPos, int iterations) {
         this.blockPath = path;
         this.reachedTarget = reachedTarget;
         this.endPos = endPos;
         this.iterations = iterations;
      }
   }

   public static class PathfinderSettings {
      public int maxFallDistance = 3;
      public int maxJumpHeight = 1;
      public boolean allowSwim = true;
      public int maxSwimDepth = 3;
      public boolean allowLadder = true;
      public boolean avoidHazards = true;
      public double entityHeight = 1.8;
      public double headClearance = 0.6;
      public int nearestSearchRadius = 8;
      public int maxSearchIterations = 20000;
      public boolean requireLoadedChunks = true;
      public boolean allowUnloadedChunks = true;
      public double unloadedChunkPenalty = 8.0;
      public boolean allowDiagonal = true;
      public boolean allowParkour = false;
      public boolean allowBreakBlocks = false;
   }
}
