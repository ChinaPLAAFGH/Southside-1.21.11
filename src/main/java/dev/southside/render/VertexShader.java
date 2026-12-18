package dev.southside.render;

public class VertexShader extends ShaderStage {
   public VertexShader(int shaderId, String sourceName, String source) {
      super(ShaderType.VERTEX, shaderId, sourceName, source);
   }
}
