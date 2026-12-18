package meteordevelopment.discordipc;

import com.google.gson.JsonObject;

public class RichPresence {
   private String details;
   private String state;
   private Assets assets;
   private Timestamps timestamps;

   public void setSmallImage(String key, String text) {
      if (this.assets == null) {
         this.assets = new Assets();
      }

      this.assets.smallImage = key;
      this.assets.smallText = text;
   }

   public void setState(String state) {
      this.state = state;
   }

   public void setEnd(long time) {
      if (this.timestamps == null) {
         this.timestamps = new Timestamps();
      }

      this.timestamps.end = time;
   }

   public void setLargeImage(String key, String text) {
      if (this.assets == null) {
         this.assets = new Assets();
      }

      this.assets.largeImage = key;
      this.assets.largeText = text;
   }

   public void setStart(long time) {
      if (this.timestamps == null) {
         this.timestamps = new Timestamps();
      }

      this.timestamps.start = time;
   }

   public void setDetails(String details) {
      this.details = details;
   }

   public JsonObject toJson() {
      JsonObject json = new JsonObject();
      if (this.details != null) {
         json.addProperty("details", this.details);
      }

      if (this.state != null) {
         json.addProperty("state", this.state);
      }

      if (this.assets != null) {
         JsonObject assetsJson = new JsonObject();
         if (this.assets.largeImage != null) {
            assetsJson.addProperty("large_image", this.assets.largeImage);
         }

         if (this.assets.largeText != null) {
            assetsJson.addProperty("large_text", this.assets.largeText);
         }

         if (this.assets.smallImage != null) {
            assetsJson.addProperty("small_image", this.assets.smallImage);
         }

         if (this.assets.smallText != null) {
            assetsJson.addProperty("small_text", this.assets.smallText);
         }

         json.add("assets", assetsJson);
      }

      if (this.timestamps != null) {
         JsonObject timestampsJson = new JsonObject();
         if (this.timestamps.start != null) {
            timestampsJson.addProperty("start", this.timestamps.start);
         }

         if (this.timestamps.end != null) {
            timestampsJson.addProperty("end", this.timestamps.end);
         }

         json.add("timestamps", timestampsJson);
      }

      return json;
   }

   public static class Assets {
      public String largeImage;
      public String largeText;
      public String smallImage;
      public String smallText;
   }

   public static class Timestamps {
      public Long start;
      public Long end;
   }
}
