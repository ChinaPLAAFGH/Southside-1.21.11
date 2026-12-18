package dev.southside.utils.render;

public class GlStateSnapshot {
   public boolean depthTestEnabled;
   public boolean blendEnabled;
   public boolean cullEnabled;
   public boolean scissorEnabled;
   public GlStateSnapshot next;
   public GlStateSnapshot previous;
}
