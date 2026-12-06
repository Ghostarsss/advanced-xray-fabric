package pro.mikey.xray.core.scanner;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pro.mikey.xray.XRay;
import pro.mikey.xray.utils.LazyValue;

public class ScanStore {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Logger LOGGER = LoggerFactory.getLogger(ScanStore.class);
   private static final String STORE_FILE = "scan-store.json";
   private static final LazyValue<Map<Identifier, String>> BLOCK_TO_COLOR_DEFAULTS = LazyValue.of(() -> {
      Map<Identifier, String> defaults = new HashMap<>();
      defaults.put(fromBlock(Blocks.DIAMOND_ORE), "rgb(0, 255, 0)");
      defaults.put(fromBlock(Blocks.DEEPSLATE_DIAMOND_ORE), "rgb(0, 255, 0)");
      defaults.put(fromBlock(Blocks.GOLD_ORE), "rgb(255, 215, 0)");
      defaults.put(fromBlock(Blocks.DEEPSLATE_GOLD_ORE), "rgb(255, 215, 0)");
      defaults.put(fromBlock(Blocks.IRON_ORE), "rgb(192, 192, 192)");
      defaults.put(fromBlock(Blocks.DEEPSLATE_IRON_ORE), "rgb(192, 192, 192)");
      defaults.put(fromBlock(Blocks.COAL_ORE), "rgb(0, 0, 0)");
      defaults.put(fromBlock(Blocks.DEEPSLATE_COAL_ORE), "rgb(0, 0, 0)");
      defaults.put(fromBlock(Blocks.REDSTONE_ORE), "rgb(255, 0, 0)");
      defaults.put(fromBlock(Blocks.DEEPSLATE_REDSTONE_ORE), "rgb(255, 0, 0)");
      defaults.put(fromBlock(Blocks.LAPIS_ORE), "rgb(0, 0, 255)");
      defaults.put(fromBlock(Blocks.DEEPSLATE_LAPIS_ORE), "rgb(0, 0, 255)");
      defaults.put(fromBlock(Blocks.EMERALD_ORE), "rgb(0, 128, 0)");
      defaults.put(fromBlock(Blocks.DEEPSLATE_EMERALD_ORE), "rgb(0, 128, 0)");
      defaults.put(fromBlock(Blocks.NETHER_GOLD_ORE), "rgb(255, 215, 0)");
      defaults.put(fromBlock(Blocks.NETHER_QUARTZ_ORE), "rgb(255, 255, 255)");
      defaults.put(fromBlock(Blocks.ANCIENT_DEBRIS), "rgb(128, 64, 0)");
      return defaults;
   });
   private static final Map<ScanType.Type, BiFunction<ScanType.Type, JsonObject, ScanType>> SCAN_TYPE_CREATORS = Map.of(
      ScanType.Type.BLOCK, BlockScanType::new, ScanType.Type.BLOCK_TAG, BlockTagScanType::new
   );
   private final List<ScanStore.Category> categories = new ArrayList<>();
   private final Set<ScanType> activeScanTargets = new HashSet<>();

   public void createDefaultCategories() {
      List<ScanType> entries = new ArrayList<>();
      TagKey<Block> oresTag = XRay.XPLAT.oreTag();
      Map<Identifier, String> blockColorDefaults = BLOCK_TO_COLOR_DEFAULTS.get();
      BuiltInRegistries.BLOCK
         .stream()
         .filter(e -> e.defaultBlockState().is(oresTag))
         .map(
            e -> new BlockScanType(
               e, e.getName().getString(), blockColorDefaults.getOrDefault(e.builtInRegistryHolder().key().identifier(), ScanType.randomRgbColor()), 0
            )
         )
         .forEach(entries::add);
      this.categories.add(createDefaultCategory(entries));
      this.save();
   }

   private static ScanStore.Category createDefaultCategory(List<ScanType> entries) {
      return new ScanStore.Category(new ItemStack(Blocks.DIAMOND_ORE), "Default", 65280, 0, entries);
   }

   public void addEntry(ScanType type) {
      if (this.categories.isEmpty()) {
         this.categories.add(createDefaultCategory(new ArrayList<>()));
      }

      Optional<ScanStore.Category> defaultCategory = this.categories.stream().findFirst();
      if (!defaultCategory.isEmpty()) {
         ScanStore.Category category = defaultCategory.get();
         category.entries.add(type);
         this.save();
      }
   }

   public void removeEntry(ScanType type) {
      for (ScanStore.Category category : this.categories) {
         if (category.entries.remove(type)) {
            this.save();
            return;
         }
      }

      LOGGER.warn("Scan type not found in any category: {}", type);
   }

   public void clearEntries() {
      for (ScanStore.Category category : this.categories) {
         category.entries.clear();
      }

      this.save();
   }

   public void resetToDefaults() {
      this.categories.clear();
      this.createDefaultCategories();
   }

   public int getNextOrder() {
      Optional<ScanStore.Category> firstCategory = this.categories.stream().findFirst();
      return firstCategory.isEmpty() ? 0 : firstCategory.get().entries.stream().mapToInt(ScanType::order).max().orElse(0) + 1;
   }

   public void load() {
      this.loadFromFile();
      this.updateActiveTargets();
   }

   private void loadFromFile() {
      this.categories.clear();

      JsonArray categories;
      try {
         Path configPath = XRay.XPLAT.configPath().get().resolve("scan-store.json");
         Path parentDir = configPath.getParent();
         if (Files.notExists(parentDir)) {
            Files.createDirectories(parentDir);
         }

         String jsonContent = Files.readString(configPath);
         categories = (JsonArray)GSON.fromJson(jsonContent, JsonArray.class);
      } catch (Exception e) {
         LOGGER.error("Failed to load scan store from file: {}", e.getMessage());
         return;
      }

      for (JsonElement categoryObj : categories) {
         ScanStore.Category category = ScanStore.Category.load(categoryObj.getAsJsonObject());
         this.categories.add(category);
      }
   }

   public void save() {
      this.updateActiveTargets();
      JsonArray categoriesArray = new JsonArray();

      for (ScanStore.Category category : this.categories) {
         JsonObject categoryObj = new JsonObject();
         category.save(categoryObj);
         categoriesArray.add(categoryObj);
      }

      try {
         Path configPath = XRay.XPLAT.configPath().get().resolve("scan-store.json");
         if (Files.notExists(configPath.getParent())) {
            Files.createDirectories(configPath.getParent());
         }

         Files.writeString(configPath, GSON.toJson(categoriesArray));
      } catch (Exception e) {
         LOGGER.error("Failed to save scan store to file: {}", e.getMessage());
      }
   }

   public void updateActiveTargets() {
      this.activeScanTargets.clear();

      for (ScanStore.Category category : this.categories) {
         for (ScanType scanType : category.entries) {
            if (scanType.enabled) {
               this.activeScanTargets.add(scanType);
            }
         }
      }
   }

   public List<ScanStore.Category> categories() {
      return Collections.unmodifiableList(this.categories);
   }

   public Set<ScanType> activeScanTargets() {
      return this.activeScanTargets;
   }

   private static Identifier fromBlock(Block block) {
      return block == null ? null : BuiltInRegistries.BLOCK.getKey(block);
   }

   public record Category(ItemStack icon, String name, int color, int order, List<ScanType> entries) {
      public void save(JsonObject obj) {
         obj.addProperty("name", this.name);
         obj.addProperty("color", this.color);
         obj.addProperty("order", this.order);
         JsonArray entriesArray = new JsonArray();

         for (ScanType entry : this.entries) {
            entriesArray.add(entry.save());
         }

         try {
            JsonElement iconJson = (JsonElement)ItemStack.CODEC.encodeStart(JsonOps.INSTANCE, this.icon).getOrThrow();
            obj.add("icon", iconJson.getAsJsonObject());
         } catch (Exception e) {
            ScanStore.LOGGER.warn("Failed to serialize icon for category '{}': {}", this.name, e.getMessage());
            obj.add("icon", new JsonObject());
         }

         obj.add("entries", entriesArray);
      }

      public static ScanStore.Category load(JsonObject obj) {
         JsonObject icon = obj.get("icon").getAsJsonObject();
         String name = obj.get("name").getAsString();
         int color = obj.get("color").getAsInt();
         int order = obj.get("order").getAsInt();
         JsonArray entriesArray = obj.getAsJsonArray("entries");
         ArrayList<ScanType> entries = new ArrayList<>();

         for (JsonElement entry : entriesArray) {
            JsonObject entryObj = entry.getAsJsonObject();

            try {
               ScanType.Type type = ScanType.Type.fromId(Identifier.tryParse(entryObj.get("type").getAsString()));
               BiFunction<ScanType.Type, JsonObject, ScanType> creator = ScanStore.SCAN_TYPE_CREATORS.get(type);
               if (creator == null) {
                  ScanStore.LOGGER.warn("No creator found for scan type: {}", type);
               } else {
                  ScanType scanType = creator.apply(type, entryObj);
                  entries.add(scanType);
               }
            } catch (IllegalArgumentException e) {
               ScanStore.LOGGER.warn("Unknown scan type in store: {}, data: {}", entryObj.get("type").getAsString(), entryObj);
            }
         }

         ItemStack iconStack = ItemStack.EMPTY;

         try {
            iconStack = (ItemStack)((Pair)ItemStack.CODEC.decode(JsonOps.INSTANCE, icon).getOrThrow()).getFirst();
         } catch (Exception e) {
            ScanStore.LOGGER.warn("Failed to parse icon for category '{}': {}", name, e.getMessage());
         }

         return new ScanStore.Category(iconStack, name, color, order, entries);
      }
   }
}
