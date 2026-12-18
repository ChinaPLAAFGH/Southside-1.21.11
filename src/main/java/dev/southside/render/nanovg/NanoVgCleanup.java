package dev.southside.render.nanovg;

import org.lwjgl.nanovg.NanoVGGL3;

public class NanoVgCleanup {
   public static long nvgContextHandle;

   public static void shutdown() {
      NanoVGGL3.nvgDelete(nvgContextHandle);
   }
}
