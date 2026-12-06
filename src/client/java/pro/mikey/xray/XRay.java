package pro.mikey.xray;

import java.util.ServiceLoader;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pro.mikey.xray.core.ScanController;
import pro.mikey.xray.screens.ScanManageScreen;
import pro.mikey.xray.utils.XPlatShim;

public enum XRay {
   INSTANCE;

   public static final String MOD_ID = "xray";
   private static final Logger LOGGER = LogManager.getLogger();
   public static final XPlatShim XPLAT = ServiceLoader.load(XPlatShim.class).findFirst().orElseThrow();
   private static final Category CATEGORY = Category.register(id("category"));
   public static final KeyMapping TOGGLE_KEY = new KeyMapping(I18n.get("xray.config.toggle", new Object[0]), InputConstants.KEY_BACKSLASH, CATEGORY);
   public static final KeyMapping OPEN_GUI_KEY = new KeyMapping(I18n.get("xray.config.open", new Object[0]), InputConstants.KEY_G, CATEGORY);

   public void init() {
   }

   public void onToggleKeyPressed() {
      if (this.minecraftNotReady()) {
         LOGGER.warn("Cannot toggle X-Ray, Minecraft is not ready.");
      } else {
         ScanController.INSTANCE.toggleXRay();
      }
   }

   public void onOpenGuiKeyPressed() {
      if (this.minecraftNotReady()) {
         LOGGER.warn("Cannot open GUI, Minecraft is not ready.");
      } else {
         Minecraft.getInstance().gui.setScreen(new ScanManageScreen());
      }
   }

   private boolean minecraftNotReady() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player == null || Minecraft.getInstance().gui.screen() != null || Minecraft.getInstance().level == null;
   }

   public static Identifier id(String path) {
      return Identifier.fromNamespaceAndPath("xray", path);
   }

   public static Identifier assetLocation(String path) {
      return Identifier.fromNamespaceAndPath("xray", "textures/" + path);
   }

   public static Configuration config() {
      return Configuration.INSTANCE;
   }
}
