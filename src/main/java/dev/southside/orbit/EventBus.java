package dev.southside.orbit;

import dev.southside.orbit.listeners.IListener;
import dev.southside.orbit.listeners.LambdaListener;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class EventBus implements IEventBus {
   // Bound callbacks belong to a particular receiver, regardless of its equals/hashCode implementation.
   public final Map<Object, List<IListener>> listenersByTarget = Collections.synchronizedMap(new IdentityHashMap<>());
   public final Map<Class<?>, List<IListener>> sharedListenersByClass = new ConcurrentHashMap<>();
   public final Map<Class<?>, List<IListener>> listenersByEventClass = new ConcurrentHashMap<>();
   public final List<LambdaListenerEntry> lambdaEntries = new ArrayList<>();

   @Override
   public void registerLambdaLookup(LambdaListener.LambdaLookupProvider lookupProvider) {
      synchronized (this.lambdaEntries) {
         this.lambdaEntries.add(new LambdaListenerEntry("", lookupProvider));
      }
   }

   @Override
   public boolean hasListeners(Class<?> eventClass) {
      List<IListener> listeners = this.listenersByEventClass.get(eventClass);
      return listeners != null && !listeners.isEmpty();
   }

   @Override
   public Object dispatch(Object event) {
      List<IListener> listeners = this.listenersByEventClass.get(event.getClass());
      if (listeners != null) {
         for (IListener listener : listeners) {
            listener.call(event);
         }
      }
      return event;
   }

   @Override
   public ICancellable postCancellableEvent(ICancellable event) {
      List<IListener> listeners = this.listenersByEventClass.get(event.getClass());
      if (listeners != null) {
         event.setCancelled(false);
         for (IListener listener : listeners) {
            listener.call(event);
            if (event.isCancelled()) {
               break;
            }
         }
      }
      return event;
   }

   @Override
   public void registerListenerObject(Object receiver) {
      this.registerListenerList(this.getListeners(receiver.getClass(), receiver), false);
   }

   @Override
   public void registerClassListeners(Class<?> listenerClass) {
      this.registerListenerList(this.getListeners(listenerClass, null), true);
   }

   @Override
   public void registerListener(IListener listener) {
      this.addListener(listener, false);
   }

   public void registerListenerList(List<IListener> listeners, boolean staticOnly) {
      for (IListener listener : listeners) {
         this.addListener(listener, staticOnly);
      }
   }

   public void addListener(IListener listener, boolean staticOnly) {
      if (staticOnly && !listener.isStatic()) {
         return;
      }
      List<IListener> listeners = this.listenersByEventClass.computeIfAbsent(listener.getTarget(), eventClass -> new CopyOnWriteArrayList<>());
      this.insertByPriority(listeners, listener);
   }

   public void insertByPriority(List<IListener> listeners, IListener listener) {
      int index = 0;
      while (index < listeners.size() && listener.getPriority() <= listeners.get(index).getPriority()) {
         index++;
      }
      listeners.add(index, listener);
   }

   @Override
   public void unregisterListenerObject(Object receiver) {
      this.removeListeners(this.getListeners(receiver.getClass(), receiver), false);
   }

   @Override
   public void unregisterClassListeners(Class<?> listenerClass) {
      this.removeListeners(this.getListeners(listenerClass, null), true);
   }

   @Override
   public void unregisterListener(IListener listener) {
      List<IListener> listeners = this.listenersByEventClass.get(listener.getTarget());
      if (listeners != null) {
         listeners.remove(listener);
      }
   }

   public void removeListeners(List<IListener> listeners, boolean staticOnly) {
      for (IListener listener : listeners) {
         List<IListener> registeredListeners = this.listenersByEventClass.get(listener.getTarget());
         if (registeredListeners != null && (!staticOnly || listener.isStatic())) {
            registeredListeners.remove(listener);
         }
      }
   }

   public List<IListener> getListeners(Class<?> listenerClass, Object receiver) {
      if (receiver == null) {
         return this.sharedListenersByClass.computeIfAbsent(listenerClass, type -> this.buildListenerList(type, null));
      }
      return this.listenersByTarget.computeIfAbsent(receiver, target -> this.buildListenerList(listenerClass, target));
   }

   public List<IListener> buildListenerList(Class<?> listenerClass, Object receiver) {
      List<IListener> listeners = new CopyOnWriteArrayList<>();
      this.collectListenerMethods(listeners, listenerClass, receiver);
      return listeners;
   }

   public void collectListenerMethods(List<IListener> listeners, Class<?> listenerClass, Object receiver) {
      for (Method method : listenerClass.getDeclaredMethods()) {
         if (this.isEventListenerMethod(method)) {
            listeners.add(new LambdaListener(this.findLambdaLookupProvider(listenerClass), listenerClass, receiver, method));
         }
      }

      Class<?> superclass = listenerClass.getSuperclass();
      if (superclass != null) {
         this.collectListenerMethods(listeners, superclass, receiver);
      }
   }

   public boolean isEventListenerMethod(Method method) {
      return method.isAnnotationPresent(EventHandler.class)
         && method.getReturnType() == void.class
         && method.getParameterCount() == 1
         && !method.getParameters()[0].getType().isPrimitive();
   }

   public LambdaListener.LambdaLookupProvider findLambdaLookupProvider(Class<?> listenerClass) {
      synchronized (this.lambdaEntries) {
         for (LambdaListenerEntry entry : this.lambdaEntries) {
            if (listenerClass.getName().startsWith(entry.classPrefix)) {
               return entry.lookupProvider;
            }
         }
      }
      throw new NoLambdaFactoryException(listenerClass);
   }

   public static class LambdaListenerEntry {
      public final String classPrefix;
      public final LambdaListener.LambdaLookupProvider lookupProvider;

      public LambdaListenerEntry(String classPrefix, LambdaListener.LambdaLookupProvider lookupProvider) {
         this.classPrefix = classPrefix;
         this.lookupProvider = lookupProvider;
      }
   }
}
