package pro.mikey.xray.screens;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.GpuDevice;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import pro.mikey.xray.XRay;
import pro.mikey.xray.core.OutlineRenderTarget;
import pro.mikey.xray.core.ScanController;
import pro.mikey.xray.core.scanner.ScanType;

public class HudOverlay {
   private static final Identifier CIRCLE = XRay.assetLocation("gui/circle.png");

   // Lava outline colors: full-scan path uses -65536 (0xFFFF0000). The legacy
   // live-update value 16711680 (0x00FF0000) is also counted so counts stay
   // correct for targets recorded before the color fix.
   private static final int LAVA_COLOR = -65536;
   private static final int LAVA_COLOR_LEGACY = 16711680;

   private static final int TITLE_COLOR = -16711936;
   private static final int PANEL_BG = 0x80000000;
   private static final int SWATCH_BORDER = 0xFF808080;
   private static final int TEXT_COLOR = 0xFFFFFFFF;
   private static final int TEXT_ZERO_COLOR = 0xFFAAAAAA;
   private static final int SWATCH_SIZE = 8;
   private static final long REFRESH_MS = 500L;

   private static long lastCountMs = 0L;
   private static List<Row> cachedRows = List.of();
   private static int cachedTotal = 0;
   private static int cachedPlayerY = 0;
   private static boolean hasPlayerY = false;

   private record Row(String label, int color, int count) {
   }

   public static void renderGameOverlayEvent(GuiGraphicsExtractor graphics) {
      if (ScanController.INSTANCE.isXRayActive() && XRay.config().showOverlay.get()) {
         Minecraft mc = Minecraft.getInstance();
         Font font = mc.font;
         GpuDevice gpuDevice = RenderSystem.tryGetDevice();
         boolean renderDebug = gpuDevice != null && gpuDevice.isDebuggingEnabled();
         int x = 5;
         int y = 5;
         if (renderDebug) {
            x = mc.getWindow().getGuiScaledWidth() - 10;
            y = mc.getWindow().getGuiScaledHeight() - 10;
         }

         refreshCounts(mc);

         int rowHeight = font.lineHeight + 2;
         int scaledHeight = mc.getWindow().getGuiScaledHeight();

         // Legend panel (top-left). In normal mode it also backs the title.
         List<Row> rows = cachedRows;
         String totalText = rows.isEmpty() ? null : I18n.get("xray.hud.total", new Object[]{Integer.valueOf(cachedTotal)});
         String yText = hasPlayerY ? I18n.get("xray.hud.current_y", new Object[]{Integer.valueOf(cachedPlayerY)}) : null;
         int legendTop = renderDebug ? 5 : y + rowHeight + 2;
         int maxRows = Math.max(0, (scaledHeight - legendTop - 8) / rowHeight);
         boolean overflow = rows.size() > maxRows && maxRows >= 1;
         int shownRows = overflow ? maxRows - 1 : Math.min(rows.size(), maxRows);
         String moreText = overflow ? I18n.get("xray.hud.more", new Object[]{Integer.valueOf(rows.size() - shownRows)}) : null;

         int panelX = 2;
         int panelY = 2;
         int contentX = 5;
         int panelWidth = 0;
         if (!renderDebug) {
            panelWidth = Math.max(panelWidth, 10 + font.width(I18n.get("xray.overlay", new Object[0])));
         }
         for (int i = 0; i < shownRows; i++) {
            panelWidth = Math.max(panelWidth, SWATCH_SIZE + 4 + font.width(rowText(rows.get(i))));
         }
         if (moreText != null) {
            panelWidth = Math.max(panelWidth, SWATCH_SIZE + 4 + font.width(moreText));
         }
         if (totalText != null && !rows.isEmpty()) {
            panelWidth = Math.max(panelWidth, font.width(totalText));
         }
         if (yText != null) {
            panelWidth = Math.max(panelWidth, font.width(yText));
         }
         int legendRowsHeight = ((yText != null ? 1 : 0) + shownRows + (moreText != null ? 1 : 0) + (totalText != null && !rows.isEmpty() ? 1 : 0)) * rowHeight;
         int panelHeight = (renderDebug ? 3 : y - panelY + rowHeight + 2) + legendRowsHeight + 2;
         if (panelWidth > 0 && legendRowsHeight > 0) {
            graphics.fill(panelX, panelY, panelX + panelWidth + 6, panelY + panelHeight, PANEL_BG);
         }

         // Original title (unchanged position and color).
         graphics.blit(RenderPipelines.GUI_TEXTURED, CIRCLE, x, y, 0.0F, 0.0F, 5, 5, 5, 5, TITLE_COLOR);
         int width = font.width(I18n.get("xray.overlay", new Object[0]));
         graphics.text(font, I18n.get("xray.overlay", new Object[0]), x + (!renderDebug ? 10 : -width - 5), y - (!renderDebug ? 1 : 2), TITLE_COLOR);

         // Current player Y (feet block level), above the legend rows.
         int rowY = legendTop;
         if (yText != null) {
            graphics.text(font, yText, contentX, rowY, TEXT_COLOR, true);
            rowY += rowHeight;
         }

         // Legend rows: color swatch + "name: count" (0 when nothing found).
         for (int i = 0; i < shownRows; i++) {
            Row row = rows.get(i);
            int swatchY = rowY + Math.max(0, (rowHeight - SWATCH_SIZE) / 2);
            graphics.fill(contentX, swatchY, contentX + SWATCH_SIZE, swatchY + SWATCH_SIZE, SWATCH_BORDER);
            graphics.fill(contentX + 1, swatchY + 1, contentX + SWATCH_SIZE - 1, swatchY + SWATCH_SIZE - 1, row.color() | 0xFF000000);
            graphics.text(font, rowText(row), contentX + SWATCH_SIZE + 4, rowY, row.count() > 0 ? TEXT_COLOR : TEXT_ZERO_COLOR, true);
            rowY += rowHeight;
         }
         if (moreText != null) {
            graphics.text(font, moreText, contentX + SWATCH_SIZE + 4, rowY, TEXT_ZERO_COLOR, true);
            rowY += rowHeight;
         }
         if (totalText != null && !rows.isEmpty()) {
            graphics.text(font, totalText, contentX, rowY, TEXT_COLOR, true);
         }
      }
   }

   private static String rowText(Row row) {
      return row.label() + ": " + row.count();
   }

   private static void refreshCounts(Minecraft mc) {
      long now = System.currentTimeMillis();
      if (lastCountMs != 0L && now - lastCountMs < REFRESH_MS) {
         return;
      }
      lastCountMs = now;

      if (mc.player != null) {
         cachedPlayerY = mc.player.blockPosition().getY();
         hasPlayerY = true;
      } else {
         hasPlayerY = false;
      }

      Level level = mc.level;
      if (level == null) {
         cachedRows = List.of();
         cachedTotal = 0;
         return;
      }

      try {
         List<ScanType> types = new ArrayList<>(ScanController.INSTANCE.scanStore.activeScanTargets());
         types.sort(Comparator.comparingInt(ScanType::order).thenComparing(ScanType::name));

         // Snapshot scanned positions (distinct) and lava positions.
         Set<BlockPos> distinct = new HashSet<>();
         Set<BlockPos> lavaPositions = new HashSet<>();
         synchronized (ScanController.INSTANCE.syncRenderList) {
            for (Set<OutlineRenderTarget> targets : ScanController.INSTANCE.syncRenderList.values()) {
               for (OutlineRenderTarget target : new ArrayList<>(targets)) {
                  BlockPos pos = new BlockPos(target.x(), target.y(), target.z());
                  distinct.add(pos);
                  if (target.color() == LAVA_COLOR || target.color() == LAVA_COLOR_LEGACY) {
                     lavaPositions.add(pos);
                  }
               }
            }
         }

         // Count per scan type by re-testing the block at each scanned
         // position, so two types sharing one color still count separately.
         int[] counts = new int[types.size()];
         if (!types.isEmpty() && !distinct.isEmpty()) {
            BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
            for (BlockPos pos : distinct) {
               mutable.set(pos.getX(), pos.getY(), pos.getZ());
               BlockState state = level.getBlockState(mutable);
               FluidState fluid = state.getFluidState();
               for (int i = 0; i < types.size(); i++) {
                  if (types.get(i).matches(level, mutable, state, fluid)) {
                     counts[i]++;
                  }
               }
            }
         }

         List<Row> rows = new ArrayList<>(types.size() + 1);
         for (int i = 0; i < types.size(); i++) {
            rows.add(new Row(types.get(i).name(), types.get(i).colorInt(), counts[i]));
         }
         if (ScanController.INSTANCE.isLavaActive()) {
            rows.add(new Row(Blocks.LAVA.getName().getString(), LAVA_COLOR, lavaPositions.size()));
         }
         cachedRows = rows;
         cachedTotal = distinct.size();
      } catch (ConcurrentModificationException ignored) {
         // Render list changed mid-snapshot; keep previous counts this frame.
      }
   }
}
