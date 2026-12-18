package dev.southside.orbit.listeners;

import dev.southside.Southside;
import dev.southside.orbit.EventHandler;

import java.lang.invoke.LambdaMetafactory;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodType;
import java.lang.invoke.MethodHandles.Lookup;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.function.Consumer;

public class LambdaListener implements IListener {
   public final Class<?> eventClass;
   public final boolean isStatic;
   public final int priority;
   public Consumer<Object> consumer;

   @Override
   public Class<?> getTarget() {
      return this.eventClass;
   }

   public LambdaListener(LambdaListener.LambdaLookupProvider lookupProvider, Class<?> listenerClass, Object receiver, Method listenerMethod) {
      this.eventClass = listenerMethod.getParameterTypes()[0];
      this.isStatic = Modifier.isStatic(listenerMethod.getModifiers());
      this.priority = listenerMethod.getAnnotation(EventHandler.class).priority();

      try {
         Lookup lookup = lookupProvider.lookup(listenerClass);
         MethodType listenerType = MethodType.methodType(void.class, this.eventClass);
         MethodHandle listenerHandle = lookup.unreflect(listenerMethod);
         MethodType factoryType = this.isStatic
            ? MethodType.methodType(Consumer.class)
            : MethodType.methodType(Consumer.class, listenerClass);
         MethodHandle factory = LambdaMetafactory.metafactory(
            lookup, "accept", factoryType, MethodType.methodType(void.class, Object.class), listenerHandle, listenerType
         ).getTarget();
         this.consumer = this.isStatic ? (Consumer<Object>)factory.invoke() : (Consumer<Object>)factory.invoke(receiver);
      } catch (Throwable throwable) {
         Southside.LOGGER.error("Unexpected error in LambdaListener", throwable);
      }
   }

   @Override
   public void call(Object event) {
      try {
         this.consumer.accept(event);
      } catch (Throwable throwable) {
         Southside.LOGGER.error("Unexpected error in LambdaListener", throwable);
      }
   }

   @Override
   public boolean isStatic() {
      return this.isStatic;
   }

   @Override
   public int getPriority() {
      return this.priority;
   }

   @FunctionalInterface
   public interface LambdaLookupProvider {
      Lookup lookup(Class<?> listenerClass) throws IllegalAccessException;
   }
}
