package dev.southside.utils.pair;

public class MutablePair<A, B> {
   public A first;
   public B second;

   public MutablePair(A first, B second) {
      this.first = first;
      this.second = second;
   }

   public void setFirst(A first) {
      this.first = first;
   }

   public void setSecond(B second) {
      this.second = second;
   }

   public A getFirst() {
      return this.first;
   }

   public B getSecond() {
      return this.second;
   }
}
