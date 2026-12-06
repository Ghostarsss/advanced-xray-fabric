package pro.mikey.xray.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import pro.mikey.xray.XRay;
import pro.mikey.xray.core.scanner.ScanStore;
import pro.mikey.xray.core.scanner.ScanType;

public enum ScanController {
   INSTANCE;

   private final ExecutorService SCANNER = Executors.newFixedThreadPool(4, r -> {
      Thread thread = new Thread(r, "XRay-Scanner");
      thread.setDaemon(true);
      return thread;
   });
   private final int maxStepsToScan = 5;
   public static final Set<Block> blackList = new HashSet<Block>() {
      {
         this.add(Blocks.AIR);
         this.add(Blocks.BEDROCK);
         this.add(Blocks.STONE);
         this.add(Blocks.GRASS_BLOCK);
         this.add(Blocks.DIRT);
      }
   };
   public final Map<ChunkPos, Set<OutlineRenderTarget>> syncRenderList = Collections.synchronizedMap(new HashMap<>());
   private ChunkPos lastChunkPos = null;
   public final ScanStore scanStore = new ScanStore();
   private boolean xrayActive = false;

   public void init() {
      this.scanStore.load();
   }

   public boolean isXRayActive() {
      return this.xrayActive && Minecraft.getInstance().level != null && Minecraft.getInstance().player != null;
   }

   public void toggleXRay() {
      if (!this.xrayActive) {
         this.syncRenderList.clear();
         this.xrayActive = true;
         this.requestBlockFinder(true);
         if (!XRay.config().showOverlay.get() && Minecraft.getInstance().player != null) {
            Minecraft.getInstance().player.sendSystemMessage(Component.translatable("xray.toggle.activated"));
         }
      } else {
         if (!XRay.config().showOverlay.get() && Minecraft.getInstance().player != null) {
            Minecraft.getInstance().player.sendSystemMessage(Component.translatable("xray.toggle.deactivated"));
         }

         this.xrayActive = false;
      }
   }

   public boolean isLavaActive() {
      return XRay.config().lavaActive.get();
   }

   public void toggleLava() {
      XRay.config().lavaActive.set(!XRay.config().lavaActive.get());
   }

   public int getRadius() {
      return Mth.clamp(XRay.config().radius.get(), 0, 5) * 3;
   }

   public int getHalfRange() {
      return Math.max(0, this.getRadius() / 2);
   }

   public int getVisualRadius() {
      return Math.max(1, this.getRadius());
   }

   public void incrementCurrentDist() {
      if (XRay.config().radius.get() < 5) {
         XRay.config().radius.set(XRay.config().radius.get() + 1);
      } else {
         XRay.config().radius.set(0);
      }
   }

   public void decrementCurrentDist() {
      if (XRay.config().radius.get() > 0) {
         XRay.config().radius.set(XRay.config().radius.get() - 1);
      } else {
         XRay.config().radius.set(5);
      }
   }

   private boolean playerHasMoved() {
      if (Minecraft.getInstance().player == null) {
         return false;
      }

      ChunkPos plyChunkPos = Minecraft.getInstance().player.chunkPosition();
      return this.lastChunkPos == null || !this.lastChunkPos.equals(plyChunkPos);
   }

   private void updatePlayerPosition() {
      this.lastChunkPos = Minecraft.getInstance().player.chunkPosition();
   }

   public synchronized void requestBlockFinder(boolean force) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player != null) {
         if (this.isXRayActive() && (force || this.playerHasMoved())) {
            this.updatePlayerPosition();
            if (force) {
               this.syncRenderList.clear();
               OutlineRender.clearVBOs();
            }

            if (this.scanStore.activeScanTargets().isEmpty() && !this.isLavaActive()) {
               return;
            }

            int range = this.getHalfRange();
            List<ChunkPos> chunksToScan = new ArrayList<>();
            ChunkPos playerChunkPos = player.chunkPosition();

            for (int i = playerChunkPos.x() - range; i <= playerChunkPos.x() + range; i++) {
               for (int j = playerChunkPos.z() - range; j <= playerChunkPos.z() + range; j++) {
                  chunksToScan.add(new ChunkPos(i, j));
               }
            }

            chunksToScan.sort(Comparator.comparingDouble(chunkx -> chunkx.distanceSquared(playerChunkPos)));
            Set<ChunkPos> knownChunks;
            synchronized (this.syncRenderList) {
               knownChunks = new HashSet<>(this.syncRenderList.keySet());
            }

            List<ChunkPos> newChunks = chunksToScan.stream().filter(chunkx -> !knownChunks.contains(chunkx)).toList();
            List<ChunkPos> removedChunks = knownChunks.stream().filter(chunkx -> !chunksToScan.contains(chunkx)).toList();
            if (!removedChunks.isEmpty()) {
               OutlineRender.clearVBOsFor(removedChunks);
            }

            for (ChunkPos chunk : removedChunks) {
               this.syncRenderList.remove(chunk);
            }

            for (ChunkPos chunk : newChunks) {
               this.SCANNER.submit(new ChunkScanTask(player.level(), chunk));
            }
         }
      }
   }

   public static void onBlockChange(Level level, BlockPos pos, BlockState state) {
      if (INSTANCE.isXRayActive()) {
         ChunkPos chunkPos = new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);
         Set<OutlineRenderTarget> outlineRenderTargets = INSTANCE.syncRenderList.get(chunkPos);
         if (outlineRenderTargets != null) {
            int x = pos.getX();
            int y = pos.getY();
            int z = pos.getZ();
            if (state.isAir()) {
               boolean removed = outlineRenderTargets.removeIf(target -> target.x() == x && target.y() == y && target.z() == z);
               if (removed) {
                  OutlineRender.refreshVBOForChunk(chunkPos);
               }
            } else {
               // Desired outline colors at this position (lava plus the first
               // matching scan type, as before). Stale entries from the
               // previous block at this position are removed so a block
               // changing from one target to another does not keep both
               // outlines.
               Set<Integer> desiredColors = new HashSet<>();
               if (INSTANCE.isLavaActive() && state.is(Blocks.LAVA)) {
                  desiredColors.add(-65536);
               }

               for (ScanType scanType : INSTANCE.scanStore.activeScanTargets()) {
                  if (scanType.matches(level, pos, state, state.getFluidState())) {
                     desiredColors.add(scanType.colorInt());
                     break;
                  }
               }

               boolean changed = outlineRenderTargets.removeIf(
                  target -> target.x() == x && target.y() == y && target.z() == z && !desiredColors.contains(target.color())
               );
               for (int color : desiredColors) {
                  changed |= outlineRenderTargets.add(new OutlineRenderTarget(x, y, z, color));
               }

               if (changed) {
                  OutlineRender.refreshVBOForChunk(chunkPos);
               }
            }
         }
      }
   }
}
