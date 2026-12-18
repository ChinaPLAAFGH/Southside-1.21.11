package dev.southside.render;

import com.mojang.blaze3d.opengl.GlStateManager;
import org.lwjgl.opengl.GL11C;

public class DepthState {
   public static void disableDepthWrite() {
      GlStateManager._depthMask(false);
      GlStateManager._colorMask(true, true, true, true);
   }

   public static void beginDepthPrepass() {
      GlStateManager._depthMask(true);
      org.lwjgl.opengl.GL11C.glClearDepth(1.0);
      GL11C.glClear(GL11C.GL_DEPTH_BUFFER_BIT);
      GlStateManager._enableDepthTest();
      GlStateManager._depthFunc(GL11C.GL_ALWAYS);
      GlStateManager._colorMask(false, false, false, false);
   }

   public static void resetDepthState() {
      org.lwjgl.opengl.GL11C.glClearDepth(1.0);
      GL11C.glClear(GL11C.GL_DEPTH_BUFFER_BIT);
      GlStateManager._depthFunc(GL11C.GL_LEQUAL);
      GlStateManager._depthMask(false);
   }

   public static void setDepthFuncLequal() {
      GL11C.glDepthFunc(GL11C.GL_LEQUAL);
   }

   public static void setDepthFuncNotEqual() {
      GL11C.glDepthFunc(GL11C.GL_NOTEQUAL);
   }

   public static void setDepthFuncEqual() {
      GL11C.glDepthFunc(GL11C.GL_EQUAL);
   }
}
