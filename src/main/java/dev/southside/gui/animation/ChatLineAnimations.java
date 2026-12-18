package dev.southside.gui.animation;

import cc.polyfrost.oneconfig.gui.animations.Animation;
import cc.polyfrost.oneconfig.gui.animations.EaseInOutCubic;
import cc.polyfrost.oneconfig.gui.animations.EaseOutQuad;

public class ChatLineAnimations {
   public Animation xAnimation;
   public Animation yAnimation;
   public Animation alphaAnimation;
   public Animation backgroundWidthAnimation;
   public Animation backgroundHeightAnimation;
   public Animation backgroundAlphaAnimation;

   public float getYOffset() {
      return this.yAnimation.get();
   }

   public void animateBackground(int duration, float targetWidth, float targetHeight, float targetAlpha) {
      if (targetWidth != backgroundWidthAnimation.getEnd())
         this.backgroundWidthAnimation = new EaseOutQuad(duration, this.backgroundWidthAnimation.get(), targetWidth, false);
      if (targetHeight != backgroundHeightAnimation.getEnd())
         this.backgroundHeightAnimation = new EaseOutQuad(duration, this.backgroundHeightAnimation.get(), targetHeight, false);
      if (targetAlpha != backgroundAlphaAnimation.getEnd())
         this.backgroundAlphaAnimation = new EaseOutQuad(duration, this.backgroundAlphaAnimation.get(), targetAlpha, false);
   }

   public float getBackgroundWidth() {
      return this.backgroundWidthAnimation.get();
   }

   public boolean areAnimationsFinished(boolean background) {
      boolean finished;
      if (background) {
         if (this.backgroundWidthAnimation.isFinished() && this.backgroundHeightAnimation.isFinished() && this.backgroundAlphaAnimation.isFinished()) {
            finished = true;
         } else {
            finished = false;
         }
      } else if (this.xAnimation.isFinished() && this.yAnimation.isFinished() && this.alphaAnimation.isFinished()) {
         finished = true;
      } else {
         finished = false;
      }

      return finished;
   }

   public ChatLineAnimations(int duration, float startX, float startY, float startAlpha, float startBackgroundWidth, float startBackgroundHeight, float targetX, float targetY, float targetAlpha, float targetBackgroundWidth, float targetBackgroundHeight) {
      this.xAnimation = new EaseInOutCubic(duration, startX, targetX, false);
      this.yAnimation = new EaseInOutCubic(duration, startY, targetY, false);
      this.alphaAnimation = new EaseInOutCubic(duration, startAlpha, targetAlpha, false);
      this.backgroundWidthAnimation = new EaseOutQuad(duration, startBackgroundWidth, targetBackgroundWidth, false);
      this.backgroundHeightAnimation = new EaseOutQuad(duration, startBackgroundHeight, targetBackgroundHeight, false);
      this.backgroundAlphaAnimation = new EaseOutQuad(duration, startAlpha, targetAlpha, false);
   }

   public ChatLineAnimations(int duration, float x, float y, float alpha) {
      this(duration, x, y, alpha, 0.0F, 0.0F);
   }

   public float getAlphaTarget() {
      return this.alphaAnimation.getEnd();
   }

   public float getAlpha() {
      return this.alphaAnimation.get();
   }

   public float getXOffset() {
      return this.xAnimation.get();
   }

   public float getYTarget() {
      return this.yAnimation.getEnd();
   }

   public ChatLineAnimations(int duration, float x, float y, float alpha, float backgroundWidth, float backgroundHeight) {
      this.xAnimation = new EaseInOutCubic(duration, x, x, false);
      this.yAnimation = new EaseInOutCubic(duration, y, y, false);
      this.alphaAnimation = new EaseInOutCubic(duration, alpha, alpha, false);
      this.backgroundWidthAnimation = new EaseOutQuad(duration, backgroundWidth, backgroundWidth, false);
      this.backgroundHeightAnimation = new EaseOutQuad(duration, backgroundHeight, backgroundHeight, false);
      this.backgroundAlphaAnimation = new EaseOutQuad(duration, alpha, alpha, false);
   }

   public void animateTo(int duration, float targetX, float targetY, float targetAlpha) {
      this.xAnimation = new EaseInOutCubic(duration, this.xAnimation.get(), targetX, false);
      this.yAnimation = new EaseInOutCubic(duration, this.yAnimation.get(), targetY, false);
      this.alphaAnimation = new EaseOutQuad(duration, this.alphaAnimation.get(), targetAlpha, false);
   }

   public float getXTarget() {
      return this.xAnimation.getEnd();
   }

   public float getBackgroundAlpha() {
      return this.backgroundAlphaAnimation.get();
   }

   public float getBackgroundHeight() {
      return this.backgroundHeightAnimation.get();
   }
}
