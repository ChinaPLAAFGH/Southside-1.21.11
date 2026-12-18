package dev.southside.render;

import dev.southside.utils.MinecraftInstance;
import dev.southside.utils.render.ShaderProgramInitializer;
import dev.southside.utils.render.ShaderStorageBuffer;
import dev.southside.utils.render.UniformBuffer;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.Reference;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Formatter;
import java.util.Locale;
import java.util.Map;
import net.minecraft.resources.Identifier;
import org.apache.commons.io.IOUtils;
import org.lwjgl.opengl.GL45C;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ShaderRegistry {
   private static final Logger LOGGER = LoggerFactory.getLogger(ShaderRegistry.class);
   private static final int DEFAULT_UNIFORM_BLOCK_SIZE = 136;
   private static final Map<String, ShaderStage> SHADERS = new Object2ObjectOpenHashMap<>();
   private static final Map<String, UniformBuffer> UNIFORM_BLOCKS = new Object2ObjectOpenHashMap<>();
   private static final Map<String, ShaderStorageBuffer> STORAGE_BUFFERS = new Object2ObjectOpenHashMap<>();

   public static ShaderStage compileShader(ByteBuffer sourceBuffer, String sourceName, ShaderType type) {
      int shaderId = GL45C.glCreateShader(type.glShaderType);
      if (shaderId == 0) {
         return null;
      }

      try (MemoryStack stack = MemoryStack.stackPush()) {
         long sourcePointer = stack.npointer(sourceBuffer);
         long sourceLengthPointer = stack.nint(sourceBuffer.remaining());
         GL45C.nglShaderSource(shaderId, 1, sourcePointer, sourceLengthPointer);
      } finally {
         Reference.reachabilityFence(sourceBuffer);
      }

      GL45C.glCompileShader(shaderId);
      String source = MemoryUtil.memUTF8(sourceBuffer);
      if (GL45C.glGetShaderi(shaderId, GL45C.GL_COMPILE_STATUS) == 0) {
         String infoLog = GL45C.glGetShaderInfoLog(shaderId);
         GL45C.glDeleteShader(shaderId);
         logCompilationFailure(source, infoLog);
         return null;
      }

      ShaderStage shader = new ShaderStage(type, shaderId, sourceName, source);
      SHADERS.put(sourceName, shader);
      return shader;
   }

   public static ShaderStage compileShader(String source, String sourceName, ShaderType type) {
      return compileShader(MemoryUtil.memUTF8(source), sourceName, type);
   }

   public static ShaderStage loadShader(Identifier resourceId, String sourceName, ShaderType type) {
      try (InputStream input = MinecraftInstance.client.getResourceManager().open(resourceId)) {
         return compileShader(IOUtils.toString(input, StandardCharsets.UTF_8), sourceName, type);
      } catch (IOException exception) {
         throw new RuntimeException("Failed to compile shader ", exception);
      }
   }

   public static GlProgram createProgram(ShaderStage... shaders) {
      return createProgram(false, null, shaders);
   }

   public static GlProgram createProgram(boolean bindMatrixBlock, ShaderStage... shaders) {
      return createProgram(bindMatrixBlock, null, shaders);
   }

   public static GlProgram createProgram(ShaderProgramInitializer initializer, ShaderStage... shaders) {
      return createProgram(false, initializer, shaders);
   }

   public static GlProgram createProgram(boolean bindMatrixBlock, ShaderProgramInitializer initializer, ShaderStage... shaders) {
      int programId = GL45C.glCreateProgram();
      for (ShaderStage shader : shaders) {
         shader.attachProgram(programId);
      }

      GL45C.glLinkProgram(programId);
      if (GL45C.glGetProgrami(programId, GL45C.GL_LINK_STATUS) == 0) {
         try {
            String infoLog = GL45C.glGetProgramInfoLog(programId);
            String[] sourceNames = new String[shaders.length];
            for (int index = 0; index < shaders.length; index++) {
               sourceNames[index] = shaders[index].getSourceName() + " / " + shaders[index].getType().displayName;
            }

            String[] sources = new String[shaders.length];
            for (int index = 0; index < shaders.length; index++) {
               sources[index] = shaders[index].getSource();
            }

            logLinkFailure(sourceNames, sources, infoLog);
            return null;
         } finally {
            GL45C.glDeleteProgram(programId);
         }
      }

      for (ShaderStage shader : shaders) {
         shader.detachProgram(programId);
         if (shader.isFragment()) {
            SHADERS.remove(shader.getSourceName()).delete();
         }
      }

      GlProgram program = new GlProgram(programId);
      if (bindMatrixBlock) {
         program.bindUniformBlock("MatrixBlock");
      }
      if (initializer != null) {
         initializer.initialize(program);
      }
      return program;
   }

   public static UniformBuffer createUniformBlock(int sizeBytes) {
      UniformBuffer buffer = new UniformBuffer();
      buffer.allocateStorage(sizeBytes);
      return buffer;
   }

   public static UniformBuffer getOrCreateUniformBlock(String name) {
      return UNIFORM_BLOCKS.computeIfAbsent(name, ignored -> createUniformBlock(DEFAULT_UNIFORM_BLOCK_SIZE));
   }

   public static UniformBuffer getUniformBlock(String name) {
      return UNIFORM_BLOCKS.get(name);
   }

   public static void bindUniformBlock(String name) {
      UniformBuffer buffer = getUniformBlock(name);
      if (buffer != null) {
         buffer.bindBase();
      }
   }

   public static ShaderStorageBuffer createShaderStorageBuffer(int sizeBytes) {
      ShaderStorageBuffer buffer = new ShaderStorageBuffer();
      buffer.allocate(sizeBytes);
      return buffer;
   }

   public static ShaderStorageBuffer getOrCreateShaderStorageBuffer(String name, int sizeBytes) {
      return STORAGE_BUFFERS.computeIfAbsent(name, ignored -> createShaderStorageBuffer(sizeBytes));
   }

   public static ShaderStorageBuffer getShaderStorageBuffer(String name) {
      return STORAGE_BUFFERS.get(name);
   }

   public static void bindShaderStorageBuffer(String name, int binding) {
      ShaderStorageBuffer buffer = getShaderStorageBuffer(name);
      if (buffer != null) {
         buffer.bindBase(binding);
      }
   }

   public static void closeBuffers() {
      UNIFORM_BLOCKS.values().forEach(UniformBuffer::close);
      STORAGE_BUFFERS.values().forEach(ShaderStorageBuffer::close);
      UNIFORM_BLOCKS.clear();
      STORAGE_BUFFERS.clear();
   }

   private static void logCompilationFailure(String source, String infoLog) {
      Formatter formatter = new Formatter();
      formatter.format("Shader compilation error%n");
      formatter.format("------------------------%n");
      String[] lines = source.split("\n");
      for (int index = 0; index < lines.length; index++) {
         formatter.format(Locale.ROOT, "%4d\t%s%n", index + 1, lines[index]);
      }

      formatter.format(infoLog);
      LOGGER.error(formatter.toString());
   }

   private static void logLinkFailure(String[] sourceNames, String[] sources, String infoLog) {
      Formatter formatter = new Formatter();
      formatter.format("Program linking error%n");
      formatter.format("---------------------%n");
      for (int shaderIndex = 0; shaderIndex < sourceNames.length; shaderIndex++) {
         if (sources[shaderIndex] != null) {
            formatter.format("%s%n", sourceNames[shaderIndex]);
            String[] lines = sources[shaderIndex].split("\n");
            for (int lineIndex = 0; lineIndex < lines.length; lineIndex++) {
               formatter.format(Locale.ROOT, "%4d\t%s%n", lineIndex + 1, lines[lineIndex]);
            }
         }
      }

      formatter.format(infoLog);
      LOGGER.error(formatter.toString());
   }
}
