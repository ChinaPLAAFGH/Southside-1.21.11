package dev.southside.orbit;

import dev.southside.orbit.listeners.IListener;
import dev.southside.orbit.listeners.LambdaListener;

public interface IEventBus {
   void registerLambdaLookup(LambdaListener.LambdaLookupProvider lookupProvider);

   boolean hasListeners(Class<?> eventClass);

   Object dispatch(Object event);

   ICancellable postCancellableEvent(ICancellable event);

   void registerListenerObject(Object receiver);

   void registerClassListeners(Class<?> listenerClass);

   void registerListener(IListener listener);

   void unregisterListenerObject(Object receiver);

   void unregisterClassListeners(Class<?> listenerClass);

   void unregisterListener(IListener listener);

   default Object post(Object event) {
      return this.dispatch(event);
   }

   default Object call(Object event) {
      return this.dispatch(event);
   }

   default ICancellable postCancellable(ICancellable event) {
      return this.postCancellableEvent(event);
   }

   default void subscribe(Object receiver) {
      this.registerListenerObject(receiver);
   }

   default void subscribeClass(Class<?> listenerClass) {
      this.registerClassListeners(listenerClass);
   }

   default void subscribeListener(IListener listener) {
      this.registerListener(listener);
   }

   default void unsubscribe(Object receiver) {
      this.unregisterListenerObject(receiver);
   }

   default void unsubscribeClass(Class<?> listenerClass) {
      this.unregisterClassListeners(listenerClass);
   }

   default void unsubscribeListener(IListener listener) {
      this.unregisterListener(listener);
   }
}
