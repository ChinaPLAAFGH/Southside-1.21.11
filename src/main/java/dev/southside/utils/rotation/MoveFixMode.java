package dev.southside.utils.rotation;

public enum MoveFixMode {
   Off,
   Silent,
   Strict;


   public static MoveFixMode fromName(String name) {
      return Enum.valueOf(MoveFixMode.class, name);
   }
}
