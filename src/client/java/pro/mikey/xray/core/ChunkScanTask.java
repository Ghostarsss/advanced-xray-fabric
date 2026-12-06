package pro.mikey.xray.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import pro.mikey.xray.core.scanner.ScanType;

public class ChunkScanTask implements Runnable {
   private final Level level;
   private final int startX;
   private final int startZ;

   public ChunkScanTask(Level level, ChunkPos pos) {
      this.startX = pos.x() << 4;
      this.startZ = pos.z() << 4;
      this.level = level;
   }

   @Override
   public void run() {
      Set<OutlineRenderTarget> renderQueue = new HashSet<>();
      // Snapshot scan settings once per chunk instead of re-reading them for
      // every block; the copy also keeps this background scan safe while the
      // main thread edits the live target set.
      boolean lavaActive = ScanController.INSTANCE.isLavaActive();
      List<ScanType> targets = new ArrayList<>(ScanController.INSTANCE.scanStore.activeScanTargets());
      Set<Block> blackList = ScanController.blackList;
      int minY = this.level.getMinY();
      int maxY = this.level.getMaxY();
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

      for (int k = this.startX; k < this.startX + 16; k++) {
         for (int l = this.startZ; l < this.startZ + 16; l++) {
            for (int m = minY; m < maxY; m++) {
               pos.set(k, m, l);
               BlockState state = this.level.getBlockState(pos);
               FluidState fluidState = state.getFluidState();
               if ((fluidState.getType() == Fluids.LAVA || fluidState.getType() == Fluids.FLOWING_LAVA) && lavaActive) {
                  renderQueue.add(new OutlineRenderTarget(k, m, l, -65536));
               } else if (!blackList.contains(state.getBlock())) {
                  for (ScanType target : targets) {
                     if (target.matches(this.level, pos, state, fluidState)) {
                        renderQueue.add(new OutlineRenderTarget(k, m, l, target.colorInt()));
                     }
                  }
               }
            }
         }
      }

      ScanController.INSTANCE.syncRenderList.put(new ChunkPos(this.startX >> 4, this.startZ >> 4), renderQueue);
   }
}
