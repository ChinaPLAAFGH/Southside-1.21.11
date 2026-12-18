package dev.southside.utils.render;

import com.mojang.blaze3d.opengl.GlStateManager;
import org.lwjgl.opengl.GL11C;

public class GlStateManagerUtil {
   public static final GlStateSnapshot rootSnapshot = new GlStateSnapshot();
   public static GlStateSnapshot currentSnapshot;

   public static void enableBlend() {
      GlStateManager._enableBlend();
      GlStateManager._blendFuncSeparate(770, 771, 770, 771);
   }

   public static void disableCull() {
      GlStateManager._disableCull();
   }

   public static void disableBlend() {
      GlStateManager._disableBlend();
   }

   public static void enableCull() {
      GlStateManager._enableCull();
   }

   public static void pushState() {
      if (currentSnapshot == null) {
         currentSnapshot = new GlStateSnapshot();
         rootSnapshot.next = currentSnapshot;
         currentSnapshot.previous = rootSnapshot;
      } else {
         currentSnapshot.next = new GlStateSnapshot();
         currentSnapshot.next.previous = currentSnapshot;
         currentSnapshot = currentSnapshot.next;
      }

      currentSnapshot.depthTestEnabled = GL11C.glIsEnabled(2929);
      currentSnapshot.blendEnabled = GL11C.glIsEnabled(3042);
      currentSnapshot.cullEnabled = GL11C.glIsEnabled(2884);
      currentSnapshot.scissorEnabled = GL11C.glIsEnabled(3089);
   }

   public static void popState() {
      if (currentSnapshot != null) {
         boolean depthTestEnabled = currentSnapshot.depthTestEnabled;
         if (depthTestEnabled) {
            GlStateManager._enableDepthTest();
         } else {
            GlStateManager._disableDepthTest();
         }

         depthTestEnabled = currentSnapshot.blendEnabled;
         if (depthTestEnabled) {
            GlStateManager._enableBlend();
         } else {
            GlStateManager._disableBlend();
         }

         depthTestEnabled = currentSnapshot.cullEnabled;
         if (depthTestEnabled) {
            GlStateManager._enableCull();
         } else {
            GlStateManager._disableCull();
         }

         depthTestEnabled = currentSnapshot.scissorEnabled;
         if (depthTestEnabled) {
            GlStateManager._enableScissorTest();
         } else {
            GlStateManager._disableScissorTest();
         }

         currentSnapshot = currentSnapshot.previous;
         currentSnapshot.next = null;
      }
   }

   public static void disableDepth() {
      GlStateManager._disableDepthTest();
   }

   public static void enableDepth() {
      GlStateManager._enableDepthTest();
   }
}
