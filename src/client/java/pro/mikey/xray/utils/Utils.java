package pro.mikey.xray.utils;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public class Utils {
   public static Component safeItemStackName(ItemStack stack) {
      try {
         Component hoverName = stack.getHoverName();
         if (hoverName != null) {
            return hoverName;
         }

         Component displayName = stack.getDisplayName();
         return (Component)(displayName != null ? displayName : Component.translatable(stack.getItem().getDescriptionId()));
      } catch (Exception e) {
         return Component.literal("Unknown...");
      }
   }
}
