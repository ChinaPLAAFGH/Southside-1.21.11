package dev.southside.utils.trajectory;

import java.util.ArrayDeque;
import java.util.Queue;

public class ObjectPool<T> {
   public final Queue<T> queue = new ArrayDeque<>();
   public final InstanceFactory<T> factory;

   public ObjectPool(InstanceFactory<T> factory) {
      this.factory = factory;
   }

   public synchronized T acquire() {
      return queue.isEmpty() ? factory.create() : queue.poll();
   }

   public synchronized void recycleAll(Iterable<T> items) {
      items.forEach(queue::add);
   }

   public synchronized void recycle(T item) {
      queue.offer(item);
   }
}
