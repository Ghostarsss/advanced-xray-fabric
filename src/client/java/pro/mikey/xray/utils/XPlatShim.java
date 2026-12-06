package pro.mikey.xray.utils;

import java.nio.file.Path;
import java.util.function.Supplier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public interface XPlatShim {
   TagKey<Block> oreTag();

   Supplier<Path> configPath();

   boolean isModLoaded(String var1);
}
