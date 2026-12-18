package dev.southside.orbit.listeners;

import java.util.function.Consumer;

public class ConsumerListener<T> implements IListener {
   public final Class<T> eventClass;
   public final int priority;
   public final Consumer<T> consumer;

   public ConsumerListener(Class<T> eventClass, Consumer<T> consumer) {
      this.eventClass = eventClass;
      this.priority = 0;
      this.consumer = consumer;
   }

   @Override
   public Class<T> getTarget() {
      return this.eventClass;
   }

   @Override
   public int getPriority() {
      return this.priority;
   }

   @Override
   public boolean isStatic() {
      return false;
   }

   @Override
   @SuppressWarnings("unchecked")
   public void call(Object event) {
      this.consumer.accept((T)event);
   }
}
