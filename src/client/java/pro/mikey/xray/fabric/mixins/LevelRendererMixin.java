package pro.mikey.xray.fabric.mixins;

import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher.PreparedFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pro.mikey.xray.core.OutlineRender;

@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
   @Inject(method = "executeClassicTransparency", at = @At("TAIL"))
   private void onAfterClassicTransparency(
      ChunkSectionsToRender chunkSectionsToRender,
      @Coerce Object improvedFogTextures,
      PreparedFrame featureFrame,
      RenderPass renderPass,
      boolean hasWaterMask,
      CallbackInfo ci
   ) {
      OutlineRender.renderBlocks(renderPass);
   }
}
