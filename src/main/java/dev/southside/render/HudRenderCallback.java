package dev.southside.render;

public interface HudRenderCallback {
   default void beforeRender() {
   }

   default void onRender() {
   }

   default void afterRender() {
   }

   default void onClose() {
   }
}
