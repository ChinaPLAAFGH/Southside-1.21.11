package dev.southside.render;

import org.lwjgl.opengl.GL45C;

public class ShaderStage {
   public final ShaderType type;
   public int glShaderId;
   public final String name;
   public final String source;

   public ShaderStage(ShaderType type, int shaderId, String sourceName, String source) {
      this.type = type;
      this.glShaderId = shaderId;
      this.name = sourceName;
      this.source = source;
   }

   public int getShaderId() {
      return this.glShaderId;
   }

   public ShaderType getType() {
      return this.type;
   }

   public String getSourceName() {
      return this.name;
   }

   public String getSource() {
      return this.source;
   }

   public boolean isVertex() {
      return this.type == ShaderType.VERTEX;
   }

   public boolean isFragment() {
      return this.type == ShaderType.FRAGMENT;
   }

   public void attachProgram(int programId) {
      GL45C.glAttachShader(programId, this.glShaderId);
   }

   public void detachProgram(int programId) {
      GL45C.glDetachShader(programId, this.glShaderId);
   }

   public void delete() {
      if (this.glShaderId != 0) {
         GL45C.glDeleteShader(this.glShaderId);
         this.glShaderId = 0;
      }
   }
}
