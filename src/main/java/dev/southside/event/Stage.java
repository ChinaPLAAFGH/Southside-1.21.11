package dev.southside.event;

public enum Stage {
   PRE,
   POST;

   public static Stage fromName(String name) {
      return Enum.valueOf(Stage.class, name);
   }

}
