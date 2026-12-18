package dev.southside.gui.animation;

import java.util.function.Function;

public enum Easing {
   LINEAR(Easing::linear),
   EASE_IN_QUAD(Easing::easeInQuad),
   EASE_OUT_QUAD(Easing::easeOutQuad),
   EASE_IN_OUT_QUAD(Easing::easeInOutQuad),
   EASE_IN_CUBIC(Easing::easeInCubic),
   EASE_OUT_CUBIC(Easing::easeOutCubic),
   EASE_IN_OUT_CUBIC(Easing::easeInOutCubic),
   EASE_IN_QUART(Easing::easeInQuart),
   EASE_OUT_QUART(Easing::easeOutQuart),
   EASE_IN_OUT_QUART(Easing::easeInOutQuart),
   EASE_IN_QUINT(Easing::easeInQuint),
   EASE_OUT_QUINT(Easing::easeOutQuint),
   EASE_IN_OUT_QUINT(Easing::easeInOutQuint),
   EASE_IN_SINE(Easing::easeInSine),
   EASE_OUT_SINE(Easing::easeOutSine),
   EASE_IN_OUT_SINE(Easing::easeInOutSine),
   EASE_IN_EXPO(Easing::easeInExpo),
   EASE_OUT_EXPO(Easing::easeOutExpo),
   EASE_IN_OUT_EXPO(Easing::easeInOutExpo),
   EASE_IN_CIRC(Easing::easeInCirc),
   EASE_OUT_CIRC(Easing::easeOutCirc),
   EASE_IN_OUT_CIRC(Easing::easeInOutCirc),
   SIGMOID(Easing::sigmoid),
   EASE_OUT_ELASTIC(Easing::easeOutElastic),
   EASE_IN_BACK(Easing::easeInBack),
   EASE_OUT_BACK(Easing::easeOutBack),
   EASE_IN_OUT_ELASTIC(Easing::easeInOutElastic),
   EASE_OUT_BOUNCE(Easing::easeOutBounce),
   EASE_IN_OUT_BOUNCE(Easing::easeInOutBounce),
   EASE_IN_OUT_BACK(Easing::easeInOutBack);

   public final Function<Double, Double> function;

   private Easing(Function<Double, Double> function) {
      this.function = function;
   }

   public Function<Double, Double> getFunction() {
      return this.function;
   }

   public static Double linear(Double progress) {
      return progress;
   }

   public static Double easeInQuad(Double progress) {
      return progress * progress;
   }

   public static Double easeOutQuad(Double progress) {
      return progress * (2.0 - progress);
   }

   public static Double easeInOutQuad(Double progress) {
      return progress < 0.5 ? 2.0 * progress * progress : -1.0 + (4.0 - 2.0 * progress) * progress;
   }

   public static Double easeInCubic(Double progress) {
      return progress * progress * progress;
   }

   public static Double easeOutCubic(Double progress) {
      progress = progress - 1.0;
      return progress * progress * progress + 1.0;
   }

   public static Double easeInOutCubic(Double progress) {
      return progress < 0.5 ? 4.0 * progress * progress * progress : (progress - 1.0) * (2.0 * progress - 2.0) * (2.0 * progress - 2.0) + 1.0;
   }

   public static Double easeInQuart(Double progress) {
      return progress * progress * progress * progress;
   }

   public static Double easeOutQuart(Double progress) {
      progress = progress - 1.0;
      return 1.0 - progress * progress * progress * progress;
   }

   public static Double easeInOutQuart(Double progress) {
      double easedProgress;
      if (progress < 0.5) {
         easedProgress = 8.0 * progress * progress * progress * progress;
      } else {
         progress = progress - 1.0;
         easedProgress = 1.0 - 8.0 * progress * progress * progress * progress;
      }

      return easedProgress;
   }

   public static Double easeInQuint(Double progress) {
      return progress * progress * progress * progress * progress;
   }

   public static Double easeOutQuint(Double progress) {
      progress = progress - 1.0;
      return 1.0 + progress * progress * progress * progress * progress;
   }

   public static Double easeInOutQuint(Double progress) {
      double easedProgress;
      if (progress < 0.5) {
         easedProgress = 16.0 * progress * progress * progress * progress * progress;
      } else {
         progress = progress - 1.0;
         easedProgress = 1.0 + 16.0 * progress * progress * progress * progress * progress;
      }

      return easedProgress;
   }

   public static Double easeInSine(Double progress) {
      return 1.0 - Math.cos(progress * Math.PI / 2.0);
   }

   public static Double easeOutSine(Double progress) {
      return Math.sin(progress * Math.PI / 2.0);
   }

   public static Double easeInOutSine(Double progress) {
      return 1.0 - Math.cos(Math.PI * progress / 2.0);
   }

   public static Double easeInExpo(Double progress) {
      return progress == 0.0 ? 0.0 : Math.pow(2.0, 10.0 * progress - 10.0);
   }

   public static Double easeOutExpo(Double progress) {
      return progress == 1.0 ? 1.0 : 1.0 - Math.pow(2.0, -10.0 * progress);
   }

   public static Double easeInOutExpo(Double progress) {
      double easedProgress;
      if (progress == 0.0) {
         easedProgress = 0.0;
      } else if (progress == 1.0) {
         easedProgress = 1.0;
      } else if (progress < 0.5) {
         easedProgress = Math.pow(2.0, 20.0 * progress - 10.0) / 2.0;
      } else {
         easedProgress = (2.0 - Math.pow(2.0, -20.0 * progress + 10.0)) / 2.0;
      }

      return easedProgress;
   }

   public static Double easeInCirc(Double progress) {
      return 1.0 - Math.sqrt(1.0 - progress * progress);
   }

   public static Double easeOutCirc(Double progress) {
      progress = progress - 1.0;
      return Math.sqrt(1.0 - progress * progress);
   }

   public static Double easeInOutCirc(Double progress) {
      return progress < 0.5 ? (1.0 - Math.sqrt(1.0 - 4.0 * progress * progress)) / 2.0 : (Math.sqrt(1.0 - 4.0 * (progress - 1.0) * progress) + 1.0) / 2.0;
   }

   public static Double sigmoid(Double progress) {
      return 1.0 / (1.0 + Math.exp(-progress));
   }

   public static Double easeOutElastic(Double progress) {
      double easedProgress;
      if (progress == 0.0) {
         easedProgress = 0.0;
      } else if (progress == 1.0) {
         easedProgress = 1.0;
      } else {
         easedProgress = Math.pow(2.0, -10.0 * progress) * Math.sin((progress * 10.0 - 0.75) * (Math.PI * 2.0 / 3.0)) * 0.5 + 1.0;
      }

      return easedProgress;
   }

   public static Double easeInBack(Double progress) {
      return 2.70158 * progress * progress * progress - 1.70158 * progress * progress;
   }

   public static Double easeOutBack(Double progress) {
      return 1.0 + 2.70158 * Math.pow(progress - 1.0, 3.0) + 1.70158 * Math.pow(progress - 1.0, 2.0);
   }

   public static Double easeInOutElastic(Double progress) {
      double phaseScale = Math.PI * 4.0 / 9.0;
      double oscillation = Math.sin((20.0 * progress - 11.125) * phaseScale);
      double easedProgress;
      if (progress == 0.0) {
         easedProgress = 0.0;
      } else if (progress == 1.0) {
         easedProgress = 1.0;
      } else if (progress < 0.5) {
         easedProgress = -(Math.pow(2.0, 20.0 * progress - 10.0) * oscillation) / 2.0;
      } else {
         easedProgress = Math.pow(2.0, -20.0 * progress + 10.0) * oscillation / 2.0 + 1.0;
      }

      return easedProgress;
   }

   public static Double easeOutBounce(Double progress) {
      double quadraticCoefficient = 7.5625;
      double segmentScale = 2.75;
      if (progress < 1.0 / segmentScale) {
         return quadraticCoefficient * progress * progress;
      } else if (progress < 2.0 / segmentScale) {
         progress = progress - 1.5 / segmentScale;
         return quadraticCoefficient * progress * progress + 0.75;
      } else if (progress < 2.5 / segmentScale) {
         progress = progress - 2.25 / segmentScale;
         return quadraticCoefficient * progress * progress + 0.9375;
      } else {
         progress = progress - 2.625 / segmentScale;
         return quadraticCoefficient * progress * progress + 0.984375;
      }
   }

   public static Double easeInOutBounce(Double progress) {
      return progress < 0.5 ? (1.0 - EASE_OUT_BOUNCE.getFunction().apply(1.0 - 2.0 * progress)) / 2.0 : (1.0 + EASE_OUT_BOUNCE.getFunction().apply(2.0 * progress - 1.0)) / 2.0;
   }

   public static Double easeInOutBack(Double progress) {
      double overshoot = 1.70158;
      double scaledOvershoot = overshoot * 1.525;
      return progress < 0.5 ? Math.pow(2.0 * progress, 2.0) * ((scaledOvershoot + 1.0) * 2.0 * progress - scaledOvershoot) / 2.0 : (Math.pow(2.0 * progress - 2.0, 2.0) * ((scaledOvershoot + 1.0) * (progress * 2.0 - 2.0) + scaledOvershoot) + 2.0) / 2.0;
   }
}
