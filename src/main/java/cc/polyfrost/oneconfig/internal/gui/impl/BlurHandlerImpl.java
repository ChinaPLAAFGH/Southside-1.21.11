/*
 * This file is part of OneConfig.
 * OneConfig - Next Generation Config Library for Minecraft: Java Edition
 * Copyright (C) 2021~2023 Polyfrost.
 *   <https://polyfrost.cc> <https://github.com/Polyfrost/>
 *
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 *   OneConfig is licensed under the terms of version 3 of the GNU Lesser
 * General Public License as published by the Free Software Foundation, AND
 * under the Additional Terms Applicable to OneConfig, as published by Polyfrost,
 * either version 1.0 of the Additional Terms, or (at your option) any later
 * version.
 *
 *   This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 *   You should have received a copy of the GNU Lesser General Public
 * License.  If not, see <https://www.gnu.org/licenses/>. You should
 * have also received a copy of the Additional Terms Applicable
 * to OneConfig, as published by Polyfrost. If not, see
 * <https://polyfrost.cc/legal/oneconfig/additional-terms>
 */

package cc.polyfrost.oneconfig.internal.gui.impl;

import cc.polyfrost.oneconfig.internal.config.Preferences;
import dev.southside.event.Stage;
import dev.southside.orbit.EventHandler;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import cc.polyfrost.oneconfig.events.event.RenderEvent;
import dev.southside.event.events.SetScreenEvent;
import cc.polyfrost.oneconfig.utils.gui.BlurScreen;
import dev.southside.mixin.accessors.IGameRenderer;
import cc.polyfrost.oneconfig.libs.universal.UMinecraft;
import cc.polyfrost.oneconfig.internal.gui.BlurHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class BlurHandlerImpl implements BlurHandler {
   public static final Identifier BLUR_SHADER_ID = Identifier.parse("southside:blur");
   private static final float FADE_REFERENCE_FPS = 60.0F;
   private static final float MAX_FRAME_DELTA_SECONDS = 0.25F;
   private static final float MIN_EFFECTIVE_RADIUS = 0.01F;
   private static final float MIN_FADE_STEP = 0.005F;
   private static final float MIN_SAMPLE_RATE = 1.0F;
   private static final float RADIUS_UPDATE_TOLERANCE = 0.01F;
   private static final float SAMPLE_RATE_UPDATE_TOLERANCE = 0.01F;
   private static final long NANOS_PER_SECOND = 1_000_000_000L;
   private static final long ERROR_LOG_INTERVAL_MILLIS = 3000L;
   public final Logger logger = LogManager.getLogger("OneConfig - Blur");
   public boolean blurRequested;
   public float currentRadius;
   public float appliedRadius = -1.0F;
   public float appliedSampleRate = -1.0F;
   public PostChain postEffectProcessor;
   public long lastFrameNanos = Long.MIN_VALUE;
   public long nextLogMillis;

   public float getFrameDeltaSeconds(long nowNanos) {
      if (this.lastFrameNanos == Long.MIN_VALUE) {
         this.lastFrameNanos = nowNanos;
         return 0.0F;
      } else {
         long elapsedNanos = nowNanos - this.lastFrameNanos;
         this.lastFrameNanos = nowNanos;
         return elapsedNanos <= 0L ? 0.0F : Math.min(MAX_FRAME_DELTA_SECONDS, (float)elapsedNanos / NANOS_PER_SECOND);
      }
   }

   public void logThrottled(String message, Exception exception) {
      long nowMillis = System.currentTimeMillis();
      if (nowMillis >= this.nextLogMillis) {
         this.logger.error(message, (Throwable)exception);
         this.nextLogMillis = nowMillis + ERROR_LOG_INTERVAL_MILLIS;
      }
   }

   public float approachValue(float currentValue, float targetValue, float maxStep) {
      if (maxStep <= 0.0F || currentValue == targetValue) {
         return currentValue;
      } else {
         return currentValue < targetValue ? Math.min(targetValue, currentValue + maxStep) : Math.max(targetValue, currentValue - maxStep);
      }
   }

   public void disableBlurShader(String reason) {
      if (this.isBlurActive()) {
         try {
            ((IGameRenderer)UMinecraft.getMinecraft().gameRenderer).invokeClearPostProcessor();
            this.postEffectProcessor = null;
            this.appliedRadius = -1.0F;
            this.appliedSampleRate = -1.0F;
            this.lastFrameNanos = Long.MIN_VALUE;
            this.logger.info("Blur shader disabled ({})", reason);
         } catch (Exception exception) {
            this.logThrottled("Error disabling blur shader (" + reason + ")", exception);
         }
      }
   }

   @EventHandler
   public void onSetScreen(SetScreenEvent event) {
      this.reloadBlur(event.screen);
   }

   @Override
   public void reloadBlur(Object screen) {
      if (UMinecraft.getWorld() == null) {
         this.blurRequested = false;
         this.currentRadius = 0.0F;
         this.appliedRadius = -1.0F;
         this.appliedSampleRate = -1.0F;
         this.postEffectProcessor = null;
         this.lastFrameNanos = Long.MIN_VALUE;
         this.disableBlurShader("world not ready");
      } else {
         this.appliedRadius = -1.0F;
         this.appliedSampleRate = -1.0F;
         boolean blurEnabled = Preferences.getInstance().enableBlur.getValue();
         this.blurRequested = blurEnabled && screen instanceof BlurScreen blurScreen && blurScreen.hasBackgroundBlur();
         if (this.blurRequested) {
            if (!this.hasPostProcessor()) {
               try {
                  this.logger.info("Attempting to load blur shader: {}", BLUR_SHADER_ID);
                  ((IGameRenderer)UMinecraft.getMinecraft().gameRenderer).invokeSetPostProcessor(BLUR_SHADER_ID);
                  this.postEffectProcessor = null;
                  this.appliedRadius = -1.0F;
                  this.appliedSampleRate = -1.0F;
                  this.lastFrameNanos = Long.MIN_VALUE;
                  if (this.isBlurActive()) {
                     this.logger.info("Blur shader loaded successfully");
                  } else {
                     this.logger.warn("Blur shader failed to load - no active OneConfig blur detected");
                  }
               } catch (Exception exception) {
                  this.logThrottled("Failed to load blur shader: " + BLUR_SHADER_ID, exception);
                  this.disableBlurShader("failed to load");
               }
            }
         } else {
            if (!blurEnabled) {
               this.logger.info("Blur preference disabled, fading out");
            }
         }
      }
   }

   public void applyBlurUniforms(float radius, float sampleRate) {
      if (this.isBlurActive()) {
         try {
            PostChain processor = this.postEffectProcessor;
            if (processor == null) {
               processor = UMinecraft.getMinecraft().getShaderManager().getPostChain(BLUR_SHADER_ID, LevelTargetBundle.MAIN_TARGETS);
               this.postEffectProcessor = processor;
            }

            if (processor != null) {
               dev.southside.utils.render.BlurUniforms.update(processor, radius, sampleRate);
               this.appliedRadius = radius;
               this.appliedSampleRate = sampleRate;
            }
         } catch (Exception exception) {
            this.postEffectProcessor = null;
            this.logThrottled("Failed to update blur uniforms: radius=" + radius + ", sampleRate=" + sampleRate, exception);
         }
      }
   }

   public boolean isBlurActive() {
      Identifier postProcessorId = UMinecraft.getMinecraft().gameRenderer.currentPostEffect();
      return postProcessorId != null && postProcessorId.equals(BLUR_SHADER_ID);
   }

   @EventHandler
   public void onClientRender(RenderEvent event) {
      if (event.phase == Stage.PRE) {
         long nowNanos = System.nanoTime();
         if (UMinecraft.getWorld() == null) {
            this.blurRequested = false;
            this.currentRadius = 0.0F;
            this.appliedRadius = -1.0F;
            this.appliedSampleRate = -1.0F;
            this.postEffectProcessor = null;
            this.lastFrameNanos = Long.MIN_VALUE;
            this.disableBlurShader("world not ready");
         } else if (this.blurRequested || !(this.currentRadius <= MIN_EFFECTIVE_RADIUS) || this.isBlurActive()) {
            Preferences preferences = Preferences.getInstance();
            float maxRadius = Math.max(0.0F, preferences.blurMaxRadius.getValue().floatValue());
            float radiusPerSecond = Math.max(MIN_FADE_STEP, preferences.blurFadeStep.getValue().floatValue()) * FADE_REFERENCE_FPS;
            float sampleRate = Math.max(MIN_SAMPLE_RATE, preferences.blurSampleRate.getValue().floatValue());
            float targetRadius = this.blurRequested ? maxRadius : 0.0F;

            float deltaSeconds = this.getFrameDeltaSeconds(nowNanos);
            float maxRadiusStep = radiusPerSecond * deltaSeconds;
            this.currentRadius = this.approachValue(this.currentRadius, targetRadius, maxRadiusStep);
            if (this.currentRadius <= MIN_EFFECTIVE_RADIUS) {
               this.currentRadius = 0.0F;
               if (!this.blurRequested) {
                  this.appliedRadius = -1.0F;
                  this.appliedSampleRate = -1.0F;
                  this.postEffectProcessor = null;
                  this.disableBlurShader("fade finished");
               }
            } else {
               if (this.isBlurActive()) {
                  float radius = Math.max(this.currentRadius, MIN_EFFECTIVE_RADIUS);
                  boolean radiusWithinTolerance = Math.abs(radius - this.appliedRadius) < RADIUS_UPDATE_TOLERANCE;

                  boolean sampleRateWithinTolerance = Math.abs(sampleRate - this.appliedSampleRate) < SAMPLE_RATE_UPDATE_TOLERANCE;

                  if (!radiusWithinTolerance || !sampleRateWithinTolerance) {
                     this.applyBlurUniforms(radius, sampleRate);
                  }
               } else if (!this.hasPostProcessor()) {
                  try {
                     ((IGameRenderer)UMinecraft.getMinecraft().gameRenderer).invokeSetPostProcessor(BLUR_SHADER_ID);
                     this.postEffectProcessor = null;
                     this.appliedRadius = -1.0F;
                     this.appliedSampleRate = -1.0F;
                  } catch (Exception exception) {
                     this.logThrottled("Failed to re-load blur shader during fade update", exception);
                  }
               }
            }
         }
      }
   }

   public boolean hasPostProcessor() {
      return UMinecraft.getMinecraft().gameRenderer.currentPostEffect() != null;
   }
}
