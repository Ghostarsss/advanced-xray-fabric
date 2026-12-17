package pro.mikey.xray.core;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.AutoStorageIndexBuffer;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import java.io.Closeable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicGpuData.Transform;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pro.mikey.xray.XRay;
import pro.mikey.xray.mixins.RenderPipelinesMixin;

public class OutlineRender {
   public static final RenderPipeline NO_DEPTH_LINES_PIPELINE = RenderPipeline.builder(new Snippet[]{RenderPipelinesMixin.getMatricesFogSnippet()})
      .withVertexShader("core/rendertype_lines")
      .withFragmentShader("core/rendertype_lines")
      .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
      .withCull(false)
      .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH)
      .withPrimitiveTopology(PrimitiveTopology.LINES)
      .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
      .withLocation(XRay.id("pipeline/lines_no_depth"))
      .build();
   private static final AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.LINES);
   private static final Map<ChunkPos, OutlineRender.VBOHolder> vertexBuffers = new HashMap<>();
   private static final Set<ChunkPos> chunksToRefresh = Collections.synchronizedSet(new HashSet<>());

   public static void renderBlocks(RenderPass renderPass) {
      if (ScanController.INSTANCE.isXRayActive() && Minecraft.getInstance().player != null) {
         if (!ScanController.INSTANCE.syncRenderList.isEmpty()) {
            if (!chunksToRefresh.isEmpty()) {
               for (ChunkPos pos : chunksToRefresh) {
                  OutlineRender.VBOHolder holder = vertexBuffers.remove(pos);
                  if (holder != null) {
                     holder.close();
                  }
               }

               chunksToRefresh.clear();
            }

            for (Entry<ChunkPos, Set<OutlineRenderTarget>> chunkWithBlockData : new ArrayList<>(ScanController.INSTANCE.syncRenderList.entrySet())) {
               ChunkPos chunkPos = chunkWithBlockData.getKey();
               Set<OutlineRenderTarget> blocksWithProps = chunkWithBlockData.getValue();
               if (!blocksWithProps.isEmpty()) {
                  OutlineRender.VBOHolder holder = vertexBuffers.get(chunkPos);
                  if (holder == null) {
                     ByteBufferBuilder byteBufferBuilder = new ByteBufferBuilder(NO_DEPTH_LINES_PIPELINE.getVertexFormatBinding(0).getVertexSize() * 1024);

                     try {
                        BufferBuilder bufferBuilder = new BufferBuilder(
                           byteBufferBuilder, NO_DEPTH_LINES_PIPELINE.getPrimitiveTopology(), NO_DEPTH_LINES_PIPELINE.getVertexFormatBinding(0)
                        );
                        int originX = chunkPos.getMinBlockX();
                        int originZ = chunkPos.getMinBlockZ();

                        for (OutlineRenderTarget blockProps : new ArrayList<>(blocksWithProps)) {
                           Vector3f normal = new Vector3f();
                           if (blockProps != null) {
                              int x = blockProps.x() - originX;
                              int y = blockProps.y();
                              int z = blockProps.z() - originZ;
                              int color = blockProps.color();
                              float width = 2.0F;
                              Shapes.block()
                                 .forAllEdges(
                                    (x1, y1, z1, x2, y2, z2) -> {
                                       normal.set((float)(x2 - x1), (float)(y2 - y1), (float)(z2 - z1)).normalize();
                                       bufferBuilder.addVertex((float)(x + x1), (float)(y + y1), (float)(z + z1))
                                          .setColor(color)
                                          .setNormal(normal.x(), normal.y(), normal.z())
                                          .setLineWidth(width);
                                       bufferBuilder.addVertex((float)(x + x2), (float)(y + y2), (float)(z + z2))
                                          .setColor(color)
                                          .setNormal(normal.x(), normal.y(), normal.z())
                                          .setLineWidth(width);
                                    }
                                 );
                           }
                        }

                        MeshData meshData = bufferBuilder.buildOrThrow();

                        try {
                           int indexCount = meshData.drawState().indexCount();
                           GpuBuffer vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "Xray vertex buffer", 32, meshData.vertexBuffer());
                           vertexBuffers.put(chunkPos, new OutlineRender.VBOHolder(vertexBuffer, indexCount));
                        } catch (Throwable var22) {
                           if (meshData != null) {
                              try {
                                 meshData.close();
                              } catch (Throwable var21) {
                                 var22.addSuppressed(var21);
                              }
                           }

                           throw var22;
                        }

                        if (meshData != null) {
                           meshData.close();
                        }
                     } catch (Throwable var23) {
                        try {
                           byteBufferBuilder.close();
                        } catch (Throwable var20) {
                           var23.addSuppressed(var20);
                        }

                        throw var23;
                     }

                     byteBufferBuilder.close();
                  }

                  holder = vertexBuffers.get(chunkPos);
                  if (holder != null && holder.vertexBuffer != null && holder.indexCount != 0) {
                     Vec3 cameraPos = Minecraft.getInstance().gameRenderer.mainCamera().position();
                     Matrix4fStack matrix4fStack = RenderSystem.getModelViewStack();
                     matrix4fStack.pushMatrix();
                     matrix4fStack.translate(
                        (float)(chunkPos.getMinBlockX() - cameraPos.x()), (float)(-cameraPos.y()), (float)(chunkPos.getMinBlockZ() - cameraPos.z())
                     );
                     GpuBufferSlice[] gpubufferslice = RenderSystem.getDynamicUniforms()
                        .writeTransforms(
                           new Transform[]{new Transform(new Matrix4f(matrix4fStack), new Vector4f(1.0F, 1.0F, 1.0F, 1.0F), new Vector3f(), new Matrix4f())}
                        );
                     RenderSystem.setShaderFog(gpubufferslice[0]);
                     GpuBuffer gpuBuffer = indices.getBuffer(holder.indexCount);
                     RenderSystem.bindDefaultUniforms(renderPass);
                     renderPass.setVertexBuffer(0, holder.vertexBuffer.slice());
                     renderPass.setIndexBuffer(gpuBuffer, indices.type());
                     renderPass.setUniform("DynamicTransforms", gpubufferslice[0]);
                     renderPass.setPipeline(RenderSystem.getCompiledPipeline(NO_DEPTH_LINES_PIPELINE, renderPass.activeSubpass()));
                     renderPass.drawIndexed(holder.indexCount, 1, 0, 0, 0);
                     matrix4fStack.popMatrix();
                  }
               }
            }
         }
      }
   }

   public static void clearVBOs() {
      for (OutlineRender.VBOHolder holder : vertexBuffers.values()) {
         if (holder != null) {
            holder.close();
         }
      }

      vertexBuffers.clear();
   }

   public static void clearVBOsFor(List<ChunkPos> removedChunks) {
      if (!removedChunks.isEmpty()) {
         chunksToRefresh.addAll(removedChunks);
      }
   }

   public static void refreshVBOForChunk(ChunkPos pos) {
      chunksToRefresh.add(pos);
   }

   private record VBOHolder(GpuBuffer vertexBuffer, int indexCount) implements Closeable {
      @Override
      public void close() {
         if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
         }
      }
   }
}
