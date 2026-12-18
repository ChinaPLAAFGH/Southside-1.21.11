package dev.southside.utils;

import com.google.gson.ExclusionStrategy;
import com.google.gson.FieldAttributes;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;

public final class JsonUtil {
   public static final Gson gson = new GsonBuilder().setExclusionStrategies(new AnnotationExclusionStrategy()).create();

   private JsonUtil() {
   }

   public static GsonBuilder createPrettyGson() {
      return new GsonBuilder().setExclusionStrategies(new AnnotationExclusionStrategy()).setPrettyPrinting();
   }

   public static <T> T fromJson(String json, Class<T> type) {
      return gson.fromJson(json, type);
   }

   public static String prettyPrint(String json) {
      Gson prettyGson = new GsonBuilder().setPrettyPrinting().create();
      return prettyGson.toJson(JsonParser.parseString(json));
   }

   public static String toJson(Object value) {
      return gson.toJson(value);
   }

   public static class AnnotationExclusionStrategy implements ExclusionStrategy {
      @Override
      public boolean shouldSkipField(FieldAttributes field) {
         return field.getAnnotation(JsonExclude.class) != null;
      }

      @Override
      public boolean shouldSkipClass(Class<?> type) {
         return type.getAnnotation(JsonExclude.class) != null;
      }
   }
}
