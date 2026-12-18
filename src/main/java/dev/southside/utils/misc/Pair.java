package dev.southside.utils.misc;

public class Pair<K, V> {
   public K first;
   public V second;

   public K getFirst() {
      return this.first;
   }

   public void setFirst(K first) {
      this.first = first;
   }

   public void setSecond(V second) {
      this.second = second;
   }

   public Pair(K first, V second) {
      this.first = first;
      this.second = second;
   }

   public V getSecond() {
      return this.second;
   }
}
