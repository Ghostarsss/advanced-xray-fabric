package pro.mikey.xray.core.scanner;

import com.google.gson.JsonObject;
import java.awt.Color;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import pro.mikey.xray.XRay;

public abstract class ScanType {
   public ScanType.Type type;
   public String name;
   public String color;
   public int order;
   public boolean enabled;
   public int colorInt;

   public ScanType(ScanType.Type type, String name, String color, int order, boolean enabled) {
      this.type = type;
      this.name = name;
      this.color = color;
      this.order = order;
      this.enabled = enabled;
      this.colorInt = parseColor(color);
   }

   public ScanType(ScanType.Type type, JsonObject obj) {
      this.type = type;
      this.name = obj.get("name").getAsString();
      this.color = obj.get("color").getAsString();
      this.order = obj.get("order").getAsInt();
      this.enabled = obj.get("enabled").getAsBoolean();
      this.colorInt = parseColor(this.color);
   }

   public ScanType.Type type() {
      return this.type;
   }

   public String name() {
      return this.name;
   }

   public String color() {
      return this.color;
   }

   public int order() {
      return this.order;
   }

   public boolean enabled() {
      return this.enabled;
   }

   public int colorInt() {
      return this.colorInt;
   }

   public abstract boolean matches(Level var1, BlockPos var2, BlockState var3, FluidState var4);

   abstract void writeData(JsonObject var1);

   public JsonObject save() {
      JsonObject obj = new JsonObject();
      obj.addProperty("type", this.type.getId().toString());
      obj.addProperty("name", this.name);
      obj.addProperty("color", this.color);
      obj.addProperty("order", this.order);
      obj.addProperty("enabled", this.enabled);
      this.writeData(obj);
      return obj;
   }

   public void updateColor(String newColor) {
      this.color = newColor;
      this.colorInt = parseColor(newColor);
   }

   public void updateColor(int newColorInt) {
      this.colorInt = newColorInt;
      int a = newColorInt >> 24 & 0xFF;
      int r = newColorInt >> 16 & 0xFF;
      int g = newColorInt >> 8 & 0xFF;
      int b = newColorInt & 0xFF;
      if (this.color.startsWith("rgba(")) {
         this.color = String.format("rgba(%d, %d, %d, %d)", r, g, b, a);
      } else if (this.color.startsWith("rgb(")) {
         if (a != 255) {
            this.color = String.format("rgba(%d, %d, %d, %d)", r, g, b, a);
         } else {
            this.color = String.format("rgb(%d, %d, %d)", r, g, b);
         }
      } else if (this.color.startsWith("#")) {
         if (a != 255) {
            this.color = String.format("#%02X%02X%02X%02X", a, r, g, b);
         } else {
            this.color = String.format("#%02X%02X%02X", r, g, b);
         }
      } else if (this.color.startsWith("hsl(")) {
         float[] hsl = Color.RGBtoHSB(r, g, b, null);
         this.color = String.format("hsl(%d, %.2f%%, %.2f%%)", (int)(hsl[0] * 360.0F), hsl[1] * 100.0F, hsl[2] * 100.0F);
      } else if (this.color.startsWith("0x")) {
         this.color = String.format("#%06X", newColorInt & 16777215);
      } else {
         this.color = String.format("rgba(%d, %d, %d, %d)", r, g, b, a);
      }
   }

   public static int parseColor(String color) {
      if (color.startsWith("#")) {
         if (color.length() == 7) {
            return 0xFF000000 | Integer.parseInt(color.substring(1), 16);
         } else if (color.length() == 9) {
            return (int)Long.parseLong(color.substring(1), 16);
         } else {
            throw new IllegalArgumentException("Invalid hex color format: " + color);
         }
      } else if (color.startsWith("rgba(") && color.endsWith(")")) {
         String[] parts = color.substring(5, color.length() - 1).split(",");
         if (parts.length != 4) {
            throw new IllegalArgumentException("Invalid RGBA color format: " + color);
         }

         int r = Integer.parseInt(parts[0].trim());
         int g = Integer.parseInt(parts[1].trim());
         int b = Integer.parseInt(parts[2].trim());
         int a = Integer.parseInt(parts[3].trim());
         return a << 24 | r << 16 | g << 8 | b;
      } else if (color.startsWith("rgb(") && color.endsWith(")")) {
         String[] parts = color.substring(4, color.length() - 1).split(",");
         if (parts.length != 3) {
            throw new IllegalArgumentException("Invalid RGB color format: " + color);
         }

         int r = Integer.parseInt(parts[0].trim());
         int g = Integer.parseInt(parts[1].trim());
         int b = Integer.parseInt(parts[2].trim());
         return 0xFF000000 | r << 16 | g << 8 | b;
      } else if (color.startsWith("hsl(") && color.endsWith(")")) {
         String[] parts = color.replace("hsl(", "").replace(")", "").split(",");
         if (parts.length != 3) {
            throw new IllegalArgumentException("Invalid HSL color format: " + color);
         }

         float h = Float.parseFloat(parts[0].trim());
         float s = Float.parseFloat(parts[1].replace("%", "").trim()) / 100.0F;
         float l = Float.parseFloat(parts[2].replace("%", "").trim()) / 100.0F;
         float c = (1.0F - Math.abs(2.0F * l - 1.0F)) * s;
         float hPrime = h / 60.0F;
         float x = c * (1.0F - Math.abs(hPrime % 2.0F - 1.0F));
         float m = l - c / 2.0F;
         float r = 0.0F;
         float g = 0.0F;
         float b = 0.0F;
         switch ((int)hPrime) {
            case 0:
               r = c;
               g = x;
               break;
            case 1:
               r = x;
               g = c;
               break;
            case 2:
               g = c;
               b = x;
               break;
            case 3:
               g = x;
               b = c;
               break;
            case 4:
               r = x;
               b = c;
               break;
            case 5:
            case 6:
               r = c;
               b = x;
         }

         int ri = Math.round((r + m) * 255.0F);
         int gi = Math.round((g + m) * 255.0F);
         int bi = Math.round((b + m) * 255.0F);
         return 0xFF000000 | ri << 16 | gi << 8 | bi;
      } else if (color.startsWith("0x")) {
         return 0xFF000000 | Integer.parseInt(color.substring(2), 16);
      } else {
         throw new IllegalArgumentException("Unsupported color format: " + color);
      }
   }

   public static String randomRgbColor() {
      int r = (int)(Math.random() * 256.0);
      int g = (int)(Math.random() * 256.0);
      int b = (int)(Math.random() * 256.0);
      return String.format("rgb(%d, %d, %d)", r, g, b);
   }

   public enum Type {
      BLOCK(XRay.id("block")),
      BLOCK_TAG(XRay.id("block_tag"));

      private static final Set<ScanType.Type> values = Set.of(values());
      private final Identifier id;

      Type(Identifier id) {
         this.id = id;
      }

      public static ScanType.Type fromId(Identifier id) {
         for (ScanType.Type type : values) {
            if (type.id.equals(id)) {
               return type;
            }
         }

         throw new IllegalArgumentException("Unknown ScanType ID: " + id);
      }

      public Identifier getId() {
         return this.id;
      }
   }
}
