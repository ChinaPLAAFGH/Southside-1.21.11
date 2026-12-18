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

package cc.polyfrost.oneconfig.platform.impl;

import cc.polyfrost.oneconfig.libs.universal.UMinecraft;
import cc.polyfrost.oneconfig.platform.GLPlatform;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.ARGB;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import org.joml.Matrix4f;

public class GLPlatformImpl implements GLPlatform {
   private final Font textRenderer;

   public GLPlatformImpl() {
      textRenderer = UMinecraft.getMinecraft().font;
   }

   @Override
   public void runTask(Runnable runnable) {
      runnable.run();
   }

   @Override
   public float drawText(UMatrixStack matrices, String text, float x, float y, int argb, boolean shadow) {
      Matrix4f modelMatrix = matrices == null ? new Matrix4f() : matrices.peek().model();
      ImmediateVertexBuffer buffer = RenderBuffers.textBuffer.withMatrix(modelMatrix);
      BufferSource vertexConsumers = buffer.getVertexConsumers();
      textRenderer.drawInBatch(text, x, y, argb, shadow, buffer.getMatrix(), vertexConsumers, DisplayMode.NORMAL, 0, 15728880);
      vertexConsumers.endBatch();
      return (int)x + textRenderer.width(text);
   }

   @Override
   public int getStringWidth(String text) {
      return UMinecraft.getMinecraft().font.width(text);
   }

   @Override
   public void drawRect(UMatrixStack matrices, float x1, float y1, float x2, float y2, int argb) {
      Matrix4f modelMatrix = matrices.peek().model();
      if (x1 < x2) {
         float swap = x1;
         x1 = x2;
         x2 = swap;
      }
      if (y1 < y2) {
         float swap = y1;
         y1 = y2;
         y2 = swap;
      }
      float alpha = (float)ARGB.alpha(argb) / 255.0F;
      float red = (float)ARGB.red(argb) / 255.0F;
      float green = (float)ARGB.green(argb) / 255.0F;
      float blue = (float)ARGB.blue(argb) / 255.0F;
      BufferSource vertexConsumers = RenderBuffers.guiQuadBuffer.withMatrix(modelMatrix).getVertexConsumers();
      VertexConsumer vertices = vertexConsumers.getBuffer(RenderType.create("southside_gui", net.minecraft.client.renderer.rendertype.RenderSetup.builder(net.minecraft.client.renderer.RenderPipelines.GUI).createRenderSetup()));
      vertices.addVertex(modelMatrix, x1, y1, 0.0F).setColor(red, green, blue, alpha);
      vertices.addVertex(modelMatrix, x1, y2, 0.0F).setColor(red, green, blue, alpha);
      vertices.addVertex(modelMatrix, x2, y2, 0.0F).setColor(red, green, blue, alpha);
      vertices.addVertex(modelMatrix, x2, y1, 0.0F).setColor(red, green, blue, alpha);
      vertexConsumers.endBatch();
   }
}
