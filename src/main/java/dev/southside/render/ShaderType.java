package dev.southside.render;

import org.lwjgl.opengl.GL45C;

public enum ShaderType {
   VERTEX("Vertex", GL45C.GL_VERTEX_SHADER),
   FRAGMENT("Fragment", GL45C.GL_FRAGMENT_SHADER);

   public final String displayName;
   public final int glShaderType;

   ShaderType(String displayName, int glShaderType) {
      this.displayName = displayName;
      this.glShaderType = glShaderType;
   }
}
