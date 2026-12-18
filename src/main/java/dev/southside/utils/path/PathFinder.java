package dev.southside.utils.path;

import dev.southside.Southside;
import dev.southside.event.events.Render3DEvent;
import dev.southside.event.events.RotationEvent;
import dev.southside.module.impl.movement.StrafeFix;
import dev.southside.orbit.EventHandler;
import dev.southside.render.Render3D;
import dev.southside.utils.ChatUtils;
import dev.southside.utils.misc.Pair;
import dev.southside.utils.rotation.MoveFixMode;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.types.Rotation;
import java.awt.Color;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class PathFinder {
   public static final Minecraft minecraftClient = Minecraft.getInstance();
   public static final LinkedList<BlockPos> pathQueue = new LinkedList<>();
   public static volatile boolean active = false;
   public static final PathFinder INSTANCE = new PathFinder();
   public static boolean autoRepathEnabled = false;
   public static boolean autoJumpEnabled = false;
   public static double maxLateralDeviation = 2.0;
   public static long repathIntervalMs = 1500L;
   public static long stuckTimeoutMs = 1000L;
   public static boolean jumpWhenBlocked = true;
   public static int jumpCheckDistance = 8;
   public static long pathStepDelayMs = 120L;
   public static int maxPathSegments = 3;
   public final ExecutorService executorService = Executors.newSingleThreadExecutor(PathFinder::newWorkerThread);
   public final AtomicBoolean cancelled = new AtomicBoolean(false);
   public volatile BlockPos targetPos = null;
   public volatile Future<?> pathTask = null;
   public Vec3 lastPosition = null;
   public long lastMovedTime = 0L;
   public long lastRepathTime = 0L;
   public final AtomicBoolean followInProgress = new AtomicBoolean(false);

   public void cancel() {
      cancelled.set(true);
      if (pathTask != null) {
         pathTask.cancel(true);
      }
      synchronized (pathQueue) {
         pathQueue.clear();
      }
      active = false;
      if (minecraftClient.player != null) {
         minecraftClient.options.keyUp.setDown(false);
         minecraftClient.options.keyJump.setDown(false);
      }
   }

   private static void sendMessage(String message, ChatFormatting color) {
      if (minecraftClient.gui != null) {
         minecraftClient.gui.getChat().addMessage(
            Component.empty().append(ChatUtils.chatPrefix).append(Component.literal(message).setStyle(Style.EMPTY.withColor(color)))
         );
      }
   }

   public void notifyStitchFailed() {
      if (minecraftClient.player != null) {
         sendMessage("[PathFinder] 最终拼接失败，尝试重新开始寻路", ChatFormatting.RED);
      }
      navigateTo(targetPos);
   }

   public static void notifyNoPath() {
      if (minecraftClient.player != null) {
         sendMessage("[PathFinder] 无法找到到达目标的路径", ChatFormatting.RED);
      }
   }

   public static void notifyError(Exception exception) {
      if (minecraftClient.player != null) {
         sendMessage("[PathFinder] 寻路异常: " + exception.getMessage(), ChatFormatting.RED);
      }
   }

   public static void notifyReplanFailed() {
      if (minecraftClient.player != null) {
         sendMessage("[PathFinder] 重新规划未找到路径", ChatFormatting.RED);
      }
   }

   public boolean isBlockedAhead(Vec3 position, double deltaX, double deltaZ) {
      double distance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      if (distance < 1.0E-6) {
         return false;
      }
      double directionX = deltaX / distance;
      double directionZ = deltaZ / distance;
      BlockPos feet = new BlockPos((int) Math.floor(position.x + directionX * 0.6),
         (int) Math.floor(position.y), (int) Math.floor(position.z + directionZ * 0.6));
      BlockPos head = feet.above(1);
      boolean feetBlocked = !minecraftClient.level.getBlockState(feet).getCollisionShape(minecraftClient.level, feet).isEmpty();
      boolean headBlocked = !minecraftClient.level.getBlockState(head).getCollisionShape(minecraftClient.level, head).isEmpty();
      return feetBlocked || headBlocked;
   }

   @EventHandler
   public void onUpdate(RotationEvent event) {
      if (!active || minecraftClient.player == null || minecraftClient.level == null || minecraftClient.screen != null) {
         return;
      }
      Vec3 position = minecraftClient.player.position();
      BlockPos nearest = null;
      double nearestDistance = Double.MAX_VALUE;
      synchronized (pathQueue) {
         if (pathQueue.isEmpty()) {
            stop();
            return;
         }
         for (BlockPos point : pathQueue) {
            double distance = position.distanceToSqr(point.getCenter());
            if (distance < nearestDistance) {
               nearestDistance = distance;
               nearest = point;
            }
         }
         while (!pathQueue.isEmpty() && position.distanceToSqr(pathQueue.peek().getCenter()) < 0.2) {
            pathQueue.poll();
         }
      }
      if (nearest == null) {
         return;
      }

      double deltaX = nearest.getX() + 0.5 - position.x;
      double deltaZ = nearest.getZ() + 0.5 - position.z;
      double deltaY = nearest.getY() - position.y;
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      if (lastPosition == null) {
         lastPosition = position;
         lastMovedTime = System.currentTimeMillis();
      } else if (position.distanceToSqr(lastPosition) > 5.0E-4) {
         lastPosition = position;
         lastMovedTime = System.currentTimeMillis();
      } else if (System.currentTimeMillis() - lastMovedTime > 1000L) {
         throttledRepath();
         return;
      }

      if (horizontalDistance > maxLateralDeviation && System.currentTimeMillis() - lastRepathTime > 1500L) {
         lastRepathTime = System.currentTimeMillis();
         throttledRepath();
      } else if (horizontalDistance < 0.35 && Math.abs(deltaY) < 1.2) {
         synchronized (pathQueue) {
            pathQueue.poll();
            if (!pathQueue.isEmpty()) {
               minecraftClient.options.keyJump.setDown(false);
               return;
            }
         }
         if (isNearTarget(targetPos)) {
            active = false;
            minecraftClient.options.keyUp.setDown(false);
            minecraftClient.options.keyJump.setDown(false);
            sendMessage("[PathFinder] 到达目标", ChatFormatting.GRAY);
         } else {
            schedulePathStitch();
            minecraftClient.options.keyUp.setDown(false);
         }
      } else {
         float yaw = (float) Math.toDegrees(Math.atan2(-deltaX, deltaZ));
         if (Southside.INSTANCE.getModuleManager().getModuleByClass(StrafeFix.class).isEnabled()) {
            RotationUtils.rotationList.add(new Pair<>(new Rotation(yaw, minecraftClient.player.getXRot()), 0));
            RotationUtils.strafeFixMode = MoveFixMode.Strict;
         } else {
            minecraftClient.player.setYRot(yaw);
         }
         if (isBlockedAhead(position, deltaX, deltaZ)) {
            throttledRepath();
         } else {
            if (deltaY > 0.5 && minecraftClient.player.onGround()) {
               minecraftClient.player.jumpFromGround();
            }
            minecraftClient.options.keyUp.setDown(true);
         }
      }
   }

   public static void setPath(List<BlockPos> path) {
      synchronized (pathQueue) {
         pathQueue.clear();
         pathQueue.addAll(path);
         active = true;
      }
   }

   public void throttledRepath() {
      if (System.currentTimeMillis() - lastRepathTime >= 1500L) {
         lastRepathTime = System.currentTimeMillis();
         if (targetPos != null) {
            cancel();
            cancelled.set(false);
            pathTask = executorService.submit(this::replanPath);
         }
      }
   }

   public boolean isNearTarget(BlockPos target) {
      if (target == null) {
         return true;
      }
      Vec3 position = minecraftClient.player.position();
      double deltaX = position.x - (target.getX() + 0.5);
      double deltaZ = position.z - (target.getZ() + 0.5);
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      double verticalDistance = Math.abs(position.y - target.getY());
      return horizontalDistance <= 0.7 && verticalDistance <= 0.9;
   }

   public List<BlockPos> computePathSegments(Level world, BlockPos start, BlockPos target, BlockPathFinder.PathfinderSettings settings) {
      if (world == null || start == null || target == null) {
         return null;
      }
      LinkedList<BlockPos> path = new LinkedList<>();
      BlockPos segmentStart = start;
      int segments = 0;
      int failures = 0;
      while (segments < 8 && !cancelled.get()) {
         BlockPathFinder.PathResult result = BlockPathFinder.findPath(world, segmentStart, target, settings);
         if (result != null && result.blockPath != null && !result.blockPath.isEmpty()) {
            if (path.isEmpty()) {
               path.addAll(result.blockPath);
            } else if (path.getLast().equals(result.blockPath.getFirst())) {
               for (int index = 1; index < result.blockPath.size(); index++) {
                  path.add(result.blockPath.get(index));
               }
            } else {
               path.addAll(result.blockPath);
            }
            segments++;
            if (result.reachedTarget && result.endPos.equals(target)) {
               return path;
            }
            if (result.endPos.equals(segmentStart)) {
               if (++failures > 3) {
                  break;
               }
               settings.allowUnloadedChunks = true;
               settings.unloadedChunkPenalty = Math.max(1.0, settings.unloadedChunkPenalty / 2.0);
            } else {
               segmentStart = result.endPos;
            }
         } else if (++failures > 3) {
            return path.isEmpty() ? null : path;
         }
         waitForNextSegment();
      }
      return path.isEmpty() ? null : path;
   }

   private static void waitForNextSegment() {
      try {
         Thread.sleep(120L);
      } catch (InterruptedException ignored) {
      }
   }

   public static void stop() {
      INSTANCE.cancel();
   }

   public static void navigateTo(BlockPos target) {
      INSTANCE.startPathingTo(target);
   }

   @EventHandler
   public void onRender3D(Render3DEvent event) {
      LinkedList<BlockPos> visiblePath;
      synchronized (pathQueue) {
         visiblePath = new LinkedList<>(pathQueue);
      }
      if (visiblePath.isEmpty()) {
         return;
      }
      for (BlockPos point : visiblePath) {
         AABB box = new AABB(point);
         Render3D.boxLines(box, new Color(0, 200, 0, 120));
         Render3D.boxSides(box, new Color(0, 200, 0, 60));
      }
      AABB end = new AABB(visiblePath.getLast());
      Render3D.boxLines(end, new Color(255, 0, 0, 150));
      Render3D.boxSides(end, new Color(255, 0, 0, 100));
   }

   public void startPathingTo(BlockPos target) {
      if (minecraftClient.player != null && minecraftClient.level != null) {
         stop();
         targetPos = target;
         cancelled.set(false);
         pathTask = executorService.submit(() -> computePathTo(target));
      }
   }

   public void replanPath() {
      try {
         BlockPathFinder.PathfinderSettings settings = new BlockPathFinder.PathfinderSettings();
         settings.allowUnloadedChunks = true;
         settings.unloadedChunkPenalty = 6.0;
         settings.nearestSearchRadius = Math.max(settings.nearestSearchRadius, 12);
         List<BlockPos> path = computePathSegments(minecraftClient.level, minecraftClient.player.blockPosition(), targetPos, settings);
         if (path != null && !path.isEmpty()) {
            minecraftClient.execute(() -> setPath(path));
         } else {
            minecraftClient.execute(PathFinder::notifyReplanFailed);
         }
      } catch (Exception exception) {
         Southside.LOGGER.error("Unexpected error in PathFinder", exception);
      }
   }

   public void schedulePathStitch() {
      if (pathTask == null || pathTask.isDone()) {
         pathTask = executorService.submit(this::stitchPath);
      }
   }

   public static Thread newWorkerThread(Runnable task) {
      Thread thread = new Thread(task, "AIWalk-Stitcher");
      thread.setDaemon(true);
      return thread;
   }

   public void stitchPath() {
      try {
         BlockPathFinder.PathfinderSettings settings = new BlockPathFinder.PathfinderSettings();
         settings.allowUnloadedChunks = true;
         settings.unloadedChunkPenalty = 4.0;
         settings.nearestSearchRadius = Math.max(settings.nearestSearchRadius, 12);
         List<BlockPos> path = computePathSegments(minecraftClient.level, minecraftClient.player.blockPosition(), targetPos, settings);
         if (path != null && !path.isEmpty()) {
            minecraftClient.execute(() -> setPath(path));
         } else {
            minecraftClient.execute(this::notifyStitchFailed);
         }
      } catch (Exception exception) {
         Southside.LOGGER.error("Unexpected error in PathFinder", exception);
      }
   }

   public void computePathTo(BlockPos target) {
      try {
         BlockPathFinder.PathfinderSettings settings = new BlockPathFinder.PathfinderSettings();
         settings.allowUnloadedChunks = true;
         settings.unloadedChunkPenalty = 6.0;
         List<BlockPos> path = computePathSegments(minecraftClient.level, minecraftClient.player.blockPosition(), target, settings);
         if (path == null || path.isEmpty()) {
            minecraftClient.execute(PathFinder::notifyNoPath);
            return;
         }
         minecraftClient.execute(() -> setPath(path));
      } catch (Exception exception) {
         Southside.LOGGER.error("Unexpected error in PathFinder", exception);
         minecraftClient.execute(() -> notifyError(exception));
      }
   }
}
