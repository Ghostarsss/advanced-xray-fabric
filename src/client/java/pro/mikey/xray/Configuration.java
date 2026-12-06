package pro.mikey.xray;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public enum Configuration {
   INSTANCE;

   private static final Logger LOGGER = LoggerFactory.getLogger("XRay Configuration");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final String CONFIG_FILE_NAME = "xray-client.json";
   private final List<Configuration.ConfigValue<?>> values = new ArrayList<>();
   public final Configuration.ConfigValue<Boolean> showOverlay = this.bool("showOverlay", () -> true)
      .comment("This allows you hide or show the overlay in the top right of the screen when XRay is enabled")
      .build();
   public final Configuration.ConfigValue<Integer> radius = this.integer("radius", () -> 2)
      .comment("The radius area (in chunks in each direction) that XRay will search within.")
      .comment("This is in each direction so a radius of 1 will be a 3x3 area, a radius of 2 will be a 5x5 area, etc.")
      .build();
   public final Configuration.ConfigValue<Boolean> lavaActive = this.bool("lavaActive", () -> false)
      .comment("When true, lava will automatically be added to the scan list when XRay is enabled.")
      .build();

   public void load() {
      JsonObject rootData;
      try {
         Path configPath = XRay.XPLAT.configPath().get().resolve("xray-client.json");
         if (Files.notExists(configPath.getParent())) {
            Files.createDirectories(configPath.getParent());
         }

         if (Files.notExists(configPath)) {
            this.save();
         }

         String jsonContent = Files.readString(configPath);
         rootData = (JsonObject)GSON.fromJson(jsonContent, JsonObject.class);
      } catch (Exception e) {
         LOGGER.error("Failed to load configuration file", e);
         rootData = new JsonObject();
      }

      for (Configuration.ConfigValue<?> value : this.values) {
         value.read(rootData);
      }
   }

   private void save() {
      JsonObject root = new JsonObject();

      for (Configuration.ConfigValue<?> value : this.values) {
         value.write(root);
      }

      try {
         Path configPath = XRay.XPLAT.configPath().get().resolve("xray-client.json");
         if (Files.notExists(configPath.getParent())) {
            Files.createDirectories(configPath.getParent());
         }

         Files.writeString(configPath, GSON.toJson(root));
      } catch (Exception e) {
         LOGGER.error("Failed to save configuration file: {}", e.getMessage());
      }
   }

   private Configuration.ValueBuilder<Boolean> bool(String name, Supplier<Boolean> defaultValue) {
      return new Configuration.ValueBuilder<>(name, defaultValue, JsonElement::getAsBoolean, JsonPrimitive::new);
   }

   private Configuration.ValueBuilder<Integer> integer(String name, Supplier<Integer> defaultValue) {
      return new Configuration.ValueBuilder<>(name, defaultValue, JsonElement::getAsInt, JsonPrimitive::new);
   }

   public static class ConfigValue<T> {
      private final Configuration parent;
      private T value;
      private final String name;
      private final List<String> comment;
      private final Supplier<T> defaultValue;
      private final Function<JsonElement, T> reader;
      private final Function<T, JsonElement> writer;

      public ConfigValue(
         Configuration parent, String name, Supplier<T> defaultValue, List<String> comment, Function<JsonElement, T> reader, Function<T, JsonElement> writer
      ) {
         this.parent = parent;
         this.name = name;
         this.defaultValue = defaultValue;
         this.comment = comment;
         this.reader = reader;
         this.writer = writer;
         this.value = null;
      }

      public T get() {
         if (this.value == null) {
            this.value = this.defaultValue.get();
         }

         return this.value;
      }

      public void set(T value) {
         this.value = value;
         this.parent.save();
      }

      public void write(JsonObject root) {
         JsonObject entryObj = new JsonObject();
         if (!this.comment.isEmpty()) {
            JsonArray comments = new JsonArray();

            for (String line : this.comment) {
               comments.add(new JsonPrimitive(line));
            }

            entryObj.add("comments", comments);
         }

         JsonElement jsonValue = this.writer.apply(this.get());
         entryObj.add("value", jsonValue);
         root.add(this.name, entryObj);
      }

      public void read(JsonObject rootData) {
         if (rootData.has(this.name)) {
            JsonObject element = rootData.get(this.name).getAsJsonObject();
            if (element.has("value")) {
               this.value = this.reader.apply(element.get("value"));
            }
         }
      }
   }

   private class ValueBuilder<T> {
      private final String name;
      private final Supplier<T> defaultValue;
      private final List<String> comment = new ArrayList<>();
      private final Function<JsonElement, T> reader;
      private final Function<T, JsonElement> writer;

      public ValueBuilder(String name, Supplier<T> defaultValue, Function<JsonElement, T> reader, Function<T, JsonElement> writer) {
         this.name = name;
         this.defaultValue = defaultValue;
         this.reader = reader;
         this.writer = writer;
      }

      public Configuration.ValueBuilder<T> comment(String comment) {
         this.comment.add(comment);
         return this;
      }

      public Configuration.ConfigValue<T> build() {
         Configuration.ConfigValue<T> configValue = new Configuration.ConfigValue<>(
            Configuration.this, this.name, this.defaultValue, this.comment, this.reader, this.writer
         );
         Configuration.this.values.add(configValue);
         return configValue;
      }
   }
}
