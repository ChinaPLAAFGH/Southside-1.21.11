package dev.southside.render;

public class FragmentShader extends ShaderStage {
   public FragmentShader(int shaderId, String sourceName, String source) {
      super(ShaderType.FRAGMENT, shaderId, sourceName, source);
   }
}
