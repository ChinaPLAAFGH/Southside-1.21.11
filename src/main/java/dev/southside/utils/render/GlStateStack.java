package dev.southside.utils.render;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import org.lwjgl.opengl.GL30;

public final class GlStateStack {
   private static final int GL_VERSION;
   // One scratch snapshot per active nesting level on the render thread.
   private static final ArrayList<GlStateBackup> snapshots = new ArrayList<>();
   private static int depth;

   private GlStateStack() {
   }

   public static void push() {
      RenderSystem.assertOnRenderThread();
      if (depth == snapshots.size()) {
         snapshots.add(new GlStateBackup(GL_VERSION));
      }
      snapshots.get(depth).capture();
      depth++;
   }

   public static void pop() {
      RenderSystem.assertOnRenderThread();
      if (depth == 0) {
         throw new IllegalStateException("No state to restore.");
      }
      snapshots.get(--depth).restore();
   }

   static {
      int[] majorVersion = new int[1];
      int[] minorVersion = new int[1];
      GL30.glGetIntegerv(GL30.GL_MAJOR_VERSION, majorVersion);
      GL30.glGetIntegerv(GL30.GL_MINOR_VERSION, minorVersion);
      GL_VERSION = majorVersion[0] * 100 + minorVersion[0] * 10;
   }
}
