package dev.southside.config;

import com.google.gson.JsonObject;

public interface JsonSerializable<T> {
   T deserialize(JsonObject jsonObject);

   JsonObject serialize();
}
