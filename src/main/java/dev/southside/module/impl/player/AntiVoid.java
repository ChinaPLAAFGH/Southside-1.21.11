package dev.southside.module.impl.player;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import dev.southside.Southside;
import dev.southside.event.PacketDirection;
import dev.southside.event.Stage;
import dev.southside.event.events.MotionEvent;
import dev.southside.event.events.MovementInputEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.Render2DEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.module.impl.world.Scaffold;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.ChatUtils;
import dev.southside.utils.ElapsedTimer;
import dev.southside.utils.player.FallingPlayer;
import dev.southside.utils.player.VoidUtil;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.trajectory.LandingAssessor;
import dev.southside.utils.trajectory.LandingAssessor.ProjectileSimulationResult;
import dev.southside.utils.types.Rotation;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.EnderpearlItem;

public class AntiVoid extends Module {
   public final Slider fallDistance = new Slider("Fall Distance", 3, 1, 10, 1);
   public final Switch debug = new Switch("Debug", false);
   public final Slider maxAttemptTimes = new Slider("Max Attempt Times", 1, 2, 5);

   private PearlSearch currentSearch;
   private int attemptCount;
   private boolean awaitingTeleport;
   private boolean throwAttempted;
   private boolean scaffoldAllowed;
   private boolean activatedScaffold;
   private boolean activatedStuck;

   public AntiVoid() {
      super(Category.Player, "AntiVoid", "Automatically throws ender pearls when falling into the void");
   }

   @Override
   public void onDisable() {
      awaitingTeleport = false;
      throwAttempted = false;
      scaffoldAllowed = false;
      resetSearch();
      disableOwnedScaffold();
      super.onDisable();
   }

   @EventHandler
   public void onMotion(MotionEvent event) {
      if (mc.player == null || mc.level == null) {
         return;
      }
      if (mc.player.onGround()) {
         attemptCount = 0;
         throwAttempted = false;
         awaitingTeleport = false;
         scaffoldAllowed = false;
         resetSearch();
         disableOwnedScaffold();
      }
      if (event.getPhase() == Stage.POST) {
         consumeSearchResult();
      } else if (currentSearch == null && !awaitingTeleport && !throwAttempted && isFallingIntoVoid()
         && mc.player.getDeltaMovement().y < -1.0 && !mc.player.onGround()
         && attemptCount < maxAttemptTimes.getValue().intValue()) {
         int pearlSlot = findEnderPearlSlot();
         if (pearlSlot == -1) {
            if (debug.getValue()) {
               ChatUtils.sendError(Component.literal("AntiVoid: 热键栏中没有珍珠"));
            }
            return;
         }
         attemptCount++;
         mc.player.getInventory().setSelectedSlot(pearlSlot);
         startPearlSearch();
      }
   }

   private boolean isFallingIntoVoid() {
      return mc.player.getDeltaMovement().y < 0.1
         && new FallingPlayer(mc.player).findCollision(60) == null
         && !VoidUtil.hasNonCollidingBlockBelow(mc.player.getY() + mc.player.getEyeHeight(mc.player.getPose()))
         && mc.player.fallDistance > fallDistance.getValue().floatValue();
   }

   private void consumeSearchResult() {
      if (currentSearch == null) {
         return;
      }
      SearchResult result = currentSearch.result;
      if (result == null) {
         return;
      }
      Rotation rotation = result.rotation;
      boolean usable = rotation != null && result.score >= 0.15;
      if (debug.getValue() && rotation != null && result.score < 0.15) {
         ChatUtils.sendError(Component.literal(String.format(
            "§a[AntiVoid] §c分数过低 %.3f，放弃投掷（避免浪费珍珠）", result.score)));
      }
      if (usable && !throwAttempted) {
         awaitingTeleport = true;
         scaffoldAllowed = needsScaffold(result.landingBlock);
      }
      resetSearch();
      if (usable && !throwAttempted) {
         throwPearl(rotation);
         throwAttempted = true;
      } else if (debug.getValue() && rotation == null) {
         ChatUtils.sendError(Component.literal("AntiVoid: 未能找到可用的珍珠角度"));
      }
   }

   private void throwPearl(Rotation rotation) {
      if (mc.player == null || mc.gameMode == null) {
         return;
      }
      mc.player.setYRot(rotation.yaw);
      mc.player.setXRot(rotation.pitch);
      float sensitivity = mc.options.sensitivity().get().floatValue();
      float scaledSensitivity = sensitivity * 0.6F + 0.2F;
      float angleStep = scaledSensitivity * scaledSensitivity * scaledSensitivity * 1.2F;
      rotation.yaw -= rotation.yaw % angleStep;
      rotation.pitch -= rotation.pitch % angleStep;
      mc.player.connection.send(new Rot(
         rotation.yaw, rotation.pitch, mc.player.onGround(), mc.player.horizontalCollision));
      mc.player.swing(InteractionHand.MAIN_HAND);
      mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
      if (debug.getValue()) {
         ChatUtils.info(String.format("§a[AntiVoid] §f投掷珍珠 yaw=%.1f pitch=%.1f", rotation.yaw, rotation.pitch));
      }
   }

   private int findEnderPearlSlot() {
      for (int slot = 0; slot < 9; slot++) {
         if (mc.player.getInventory().getItem(slot).getItem() instanceof EnderpearlItem) {
            return slot;
         }
      }
      return -1;
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (event.getDirection() != PacketDirection.RECEIVE
         || !(event.getPacket() instanceof ClientboundPlayerPositionPacket)) {
         return;
      }
      awaitingTeleport = false;
      if (scaffoldAllowed && mc.player != null && !mc.player.onGround()) {
         Scaffold scaffold = Southside.INSTANCE.getModuleManager().getModuleByClass(Scaffold.class);
         if (mc.level != null && scaffold.getBlockCountInventory() > 0) {
            activatedScaffold = !scaffold.isEnabled();
            if (activatedScaffold) {
               scaffold.setEnabled(true);
            }
         }
      }
      scaffoldAllowed = false;
      releaseStuckIfIdle();
   }

   private void resetSearch() {
      if (currentSearch != null) {
         if (currentSearch.result == null) {
            currentSearch.cancelled = true;
         }
         currentSearch = null;
      }
      releaseStuckIfIdle();
   }

   private void releaseStuckIfIdle() {
      if (currentSearch == null && !awaitingTeleport && activatedStuck) {
         Southside.INSTANCE.getModuleManager().getModuleByClass(Stuck.class).setEnabled(false);
         activatedStuck = false;
      }
   }

   private void disableOwnedScaffold() {
      if (activatedScaffold) {
         Southside.INSTANCE.getModuleManager().getModuleByClass(Scaffold.class).setEnabled(false);
         activatedScaffold = false;
      }
   }

   @EventHandler
   public void onMovementInput(MovementInputEvent event) {
      if (currentSearch != null) {
         event.setCancelled(true);
      }
   }

   private void startPearlSearch() {
      double velocityY = mc.player.getDeltaMovement().y;
      LandingAssessor assessor = new LandingAssessor(
         mc.player.getX(), mc.player.getY(), mc.player.getZ(), velocityY - 0.05, velocityY + 0.05);
      currentSearch = new PearlSearch(assessor, mc.player.getYRot(), debug.getValue());
      currentSearch.start();
      Stuck stuck = Southside.INSTANCE.getModuleManager().getModuleByClass(Stuck.class);
      activatedStuck = !stuck.isEnabled();
      if (activatedStuck) {
         stuck.setEnabled(true);
      }
   }

   private static boolean needsScaffold(BlockPos landingBlock) {
      if (landingBlock == null || mc.level == null) {
         return false;
      }
      BlockPos below = landingBlock.below();
      return !mc.level.getBlockState(below).isRedstoneConductor(mc.level, below);
   }

   @EventHandler
   public void onRender2D(Render2DEvent event) {
      if (!debug.getValue() || mc.player == null || mc.level == null) {
         return;
      }
      double velocityY = mc.player.getDeltaMovement().y;
      LandingAssessor assessor = new LandingAssessor(
         mc.player.getX(), mc.player.getY(), mc.player.getZ(), velocityY - 0.01, velocityY + 0.02);
      String assessment = "assessment: " + assessor.evaluateRotationGrid(RotationUtils.getRotationSafely());
      String angles = "(" + mc.player.getYRot() + ", " + mc.player.getXRot() + ")";
      NanoVGHelper renderer = NanoVGHelper.INSTANCE;
      renderer.setupAndDraw(true, context -> {
         renderer.drawText(context, assessment, 20.0F, 20.0F, Color.WHITE.getRGB(), 12.0F, Fonts.REGULAR);
         renderer.drawText(context, angles, 20.0F, 35.0F, Color.WHITE.getRGB(), 12.0F, Fonts.REGULAR);
      });
   }

   private record SearchResult(Rotation rotation, BlockPos landingBlock, double score) {
   }

   private record Candidate(float yaw, float pitch, double score) {
   }

   private static final class PearlSearch extends Thread {
      private static final long SEARCH_BUDGET_MILLIS = 30;
      private static final float[] COARSE_PITCHES = {-40.0F, -20.0F, 0.0F, 20.0F, 45.0F};

      private final LandingAssessor assessor;
      private final float initialYaw;
      private final boolean debug;
      private volatile boolean cancelled;
      private volatile SearchResult result;
      private Rotation bestRotation;
      private double bestScore = -1.0;
      private int evaluationCount;

      private PearlSearch(LandingAssessor assessor, float initialYaw, boolean debug) {
         super("AntiVoid-Calculator");
         this.assessor = assessor;
         this.initialYaw = Mth.wrapDegrees(initialYaw);
         this.debug = debug;
      }

      @Override
      public void run() {
         ElapsedTimer timer = new ElapsedTimer();
         try {
            List<Candidate> candidates = findCandidates(timer);
            logCandidates(candidates, timer);
            if (!candidates.isEmpty()) {
               Candidate best = candidates.getFirst();
               bestScore = best.score;
               bestRotation = new Rotation(best.yaw, best.pitch);
            }
            int refinedCount = 0;
            for (Candidate candidate : candidates) {
               if (candidate.score <= 0.0 || hasExpired(timer)) {
                  break;
               }
               refinedCount += refine(candidate.yaw, candidate.pitch, 15.0F, 10.0F, 3.0F, 0.85, timer);
               if (bestScore >= 0.85) {
                  break;
               }
            }
            logPhase("Phase 1", "局部细化", refinedCount, timer);
            if (bestRotation != null && bestScore < 0.9 && !cancelled && timer.getElapsed() < SEARCH_BUDGET_MILLIS) {
               int fineCount = refine(bestRotation.yaw, bestRotation.pitch, 4.0F, 4.0F, 1.0F, 0.95, timer);
               logPhase("Phase 2", "精细微调", fineCount, timer);
            }
         } finally {
            publishResult(timer);
         }
      }

      private boolean hasExpired(ElapsedTimer timer) {
         return cancelled || timer.getElapsed() > SEARCH_BUDGET_MILLIS;
      }

      private List<Candidate> findCandidates(ElapsedTimer timer) {
         List<Candidate> candidates = new ArrayList<>(3);
         double velocityY = (assessor.minVelocityY + assessor.maxVelocityY) * 0.5;
         for (int yawIndex = 0; yawIndex <= 8; yawIndex++) {
            float yaw = yawIndex == 8 ? initialYaw : Mth.wrapDegrees(yawIndex * 45.0F);
            for (float pitch : COARSE_PITCHES) {
               if (hasExpired(timer)) {
                  return candidates;
               }
               double score = assessor.evaluate(new Rotation(yaw, clampPitch(pitch)), velocityY, debug);
               evaluationCount++;
               if (!(score > -1.0)) {
                  continue;
               }
               int index = 0;
               while (index < candidates.size() && !(score > candidates.get(index).score)) {
                  index++;
               }
               if (index < 3) {
                  candidates.add(index, new Candidate(yaw, pitch, score));
                  if (candidates.size() > 3) {
                     candidates.removeLast();
                  }
               }
            }
         }
         return candidates;
      }

      private int refine(float centerYaw, float centerPitch, float yawRadius, float pitchRadius,
                         float step, double sufficientScore, ElapsedTimer timer) {
         int refinedCount = 0;
         for (float yaw = centerYaw - yawRadius; yaw <= centerYaw + yawRadius; yaw += step) {
            for (float pitch = centerPitch - pitchRadius; pitch <= centerPitch + pitchRadius; pitch += step) {
               if (hasExpired(timer)) {
                  return refinedCount;
               }
               Rotation rotation = new Rotation(Mth.wrapDegrees(yaw), clampPitch(pitch));
               double score;
               try {
                  score = assessor.evaluateRotationGrid(rotation);
               } catch (Exception ignored) {
                  continue;
               }
               evaluationCount++;
               refinedCount++;
               if (score > bestScore) {
                  bestScore = score;
                  bestRotation = rotation;
               }
               if (bestScore >= sufficientScore) {
                  return refinedCount;
               }
            }
         }
         return refinedCount;
      }

      private static float clampPitch(float pitch) {
         return Mth.clamp(pitch, -89.9F, 89.9F);
      }

      private BlockPos findLandingBlock() {
         if (bestRotation == null || mc.player == null || mc.level == null) {
            return null;
         }
         Rotation rotation = new Rotation(bestRotation.yaw, bestRotation.pitch);
         if (!(rotation.pitch <= 90.0F)) {
            rotation.pitch = 90.0F;
         }
         if (rotation.pitch < -90.0F) {
            rotation.pitch = -90.0F;
         }
         ProjectileSimulationResult simulation = assessor.simulateProjectile(
            rotation, (assessor.minVelocityY + assessor.maxVelocityY) * 0.5);
         return simulation.blockHitResult() == null ? null : simulation.blockHitResult().getBlockPos();
      }

      private void publishResult(ElapsedTimer timer) {
         BlockPos landingBlock = null;
         try {
            if (!cancelled) {
               landingBlock = findLandingBlock();
               if (debug) {
                  logResult(landingBlock, timer);
               }
            }
         } finally {
            result = new SearchResult(bestRotation, landingBlock, bestScore);
         }
      }

      private void logCandidates(List<Candidate> candidates, ElapsedTimer timer) {
         if (!debug) {
            return;
         }
         StringBuilder message = new StringBuilder("§a[AntiVoid] §ePhase 0§f 候选筛选 (")
            .append(evaluationCount).append(" evals, ").append(timer.getElapsed()).append("ms)");
         for (int index = 0; index < candidates.size() && candidates.get(index).score > 0.0; index++) {
            Candidate candidate = candidates.get(index);
            message.append(String.format("\n  §7#%d§f yaw=%.0f pitch=%.0f score=%.3f",
               index + 1, candidate.yaw, candidate.pitch, candidate.score));
         }
         log(message.toString(), false);
      }

      private void logPhase(String phase, String description, int count, ElapsedTimer timer) {
         if (debug) {
            String best = bestRotation == null ? "none" : String.format(
               "yaw=%.1f pitch=%.1f score=%.3f", bestRotation.yaw, bestRotation.pitch, bestScore);
            log(String.format("§a[AntiVoid] §e%s§f %s (%d evals, %dms) best: %s",
               phase, description, count, timer.getElapsed(), best), false);
         }
      }

      private void logResult(BlockPos landingBlock, ElapsedTimer timer) {
         if (bestRotation == null) {
            log(String.format("§a[AntiVoid] §c失败§f 未找到可用角度 | %d evals %dms",
               evaluationCount, timer.getElapsed()), true);
            return;
         }
         String position = landingBlock == null ? "unknown" : String.format(
            "(%d, %d, %d)", landingBlock.getX(), landingBlock.getY(), landingBlock.getZ());
         log(String.format("§a[AntiVoid] §b完成§f yaw=%.1f pitch=%.1f score=%.3f | %d evals %dms | 落点=%s scaffold=%b",
            bestRotation.yaw, bestRotation.pitch, bestScore, evaluationCount,
            timer.getElapsed(), position, needsScaffold(landingBlock)), false);
      }

      private static void log(String message, boolean error) {
         mc.execute(() -> {
            if (error) {
               ChatUtils.sendError(Component.literal(message));
            } else {
               ChatUtils.info(message);
            }
         });
      }
   }
}
