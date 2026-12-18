package dev.southside.render.nanovg;

import org.lwjgl.nanovg.NanoVG;

/** Rounded rectangle paths with curvature that falls to zero at each straight edge. */
public final class ContinuousCorners {
   private static final float CORNER_SPAN = 1.25F;
   private static final float MIDPOINT = 0.1591036F;
   private static final float EDGE_CONTROL = 0.556F;

   private ContinuousCorners() {}

   public static void rect(long vg, float x, float y, float width, float height, float radius) {
      rect(vg, x, y, width, height, radius, radius, radius, radius);
   }

   public static void rect(long vg, float x, float y, float width, float height,
                           float topLeft, float topRight, float bottomRight, float bottomLeft) {
      if (width <= 0.0F || height <= 0.0F) {
         return;
      }
      float maxSpan = Math.min(width, height) * 0.5F;
      float tl = span(topLeft, maxSpan);
      float tr = span(topRight, maxSpan);
      float br = span(bottomRight, maxSpan);
      float bl = span(bottomLeft, maxSpan);
      if (tl == 0.0F && tr == 0.0F && br == 0.0F && bl == 0.0F) {
         NanoVG.nvgRect(vg, x, y, width, height);
         return;
      }
      float right = x + width;
      float bottom = y + height;
      NanoVG.nvgMoveTo(vg, x, y + tl);
      corner(vg, x, y, 0.0F, tl, tl, 0.0F);
      NanoVG.nvgLineTo(vg, right - tr, y);
      corner(vg, right, y, -tr, 0.0F, 0.0F, tr);
      NanoVG.nvgLineTo(vg, right, bottom - br);
      corner(vg, right, bottom, 0.0F, -br, -br, 0.0F);
      NanoVG.nvgLineTo(vg, x + bl, bottom);
      corner(vg, x, bottom, bl, 0.0F, 0.0F, -bl);
      NanoVG.nvgClosePath(vg);
   }

   private static float span(float radius, float maxSpan) {
      return Math.min(Math.max(0.0F, radius) * CORNER_SPAN, maxSpan);
   }

   private static void corner(long vg, float x, float y, float ax, float ay, float bx, float by) {
      if (ax == 0.0F && ay == 0.0F) {
         return;
      }
      // Two mirrored cubics approximate a fourth-order superellipse. The two control
      // points nearest each straight edge lie on that edge, so the join has zero curvature.
      NanoVG.nvgBezierTo(vg, x + ax * EDGE_CONTROL, y + ay * EDGE_CONTROL,
         x + ax * (2.0F * MIDPOINT), y + ay * (2.0F * MIDPOINT),
         x + (ax + bx) * MIDPOINT, y + (ay + by) * MIDPOINT);
      NanoVG.nvgBezierTo(vg, x + bx * (2.0F * MIDPOINT), y + by * (2.0F * MIDPOINT),
         x + bx * EDGE_CONTROL, y + by * EDGE_CONTROL, x + bx, y + by);
   }
}
