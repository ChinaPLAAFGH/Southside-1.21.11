package dev.southside.orbit.listeners;

public interface IListener {
   int getPriority();

   Class<?> getTarget();

   @Deprecated
   boolean isStatic();

   void call(Object event);
}
