package dev.southside.orbit;

public interface ICancellable {
   boolean isCancelled();

   void setCancelled(boolean cancelled);

   default void cancel() {
      this.setCancelled(true);
   }
}
