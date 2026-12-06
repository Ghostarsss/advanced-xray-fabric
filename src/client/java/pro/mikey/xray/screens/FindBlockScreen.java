package pro.mikey.xray.screens;

import java.awt.Color;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.ObjectSelectionList.Entry;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;
import pro.mikey.xray.core.ScanController;
import pro.mikey.xray.screens.helpers.GuiBase;

public class FindBlockScreen extends GuiBase {
   private FindBlockScreen.ScrollingBlockList blockList;
   private EditBox search;
   private String lastSearched = "";

   public FindBlockScreen() {
      super(false);
   }

   public void init() {
      this.blockList = new FindBlockScreen.ScrollingBlockList(this.getWidth() / 2 + 1, this.getHeight() / 2 - 12, 202, 182);
      this.addRenderableWidget(this.blockList);
      this.search = new EditBox(this.getFontRender(), this.getWidth() / 2 - 100, this.getHeight() / 2 + 85, 140, 18, Component.literal(""));
      this.search.setFocused(true);
      this.setFocused(this.search);
      this.addRenderableWidget(
         Button.builder(Component.translatable("xray.single.cancel"), b -> Minecraft.getInstance().gui.setScreen(new ScanManageScreen()))
            .pos(this.getWidth() / 2 + 43, this.getHeight() / 2 + 84)
            .size(60, 20)
            .build()
      );
      this.reloadBlocks();
   }

   public void tick() {
      if (!this.search.getValue().equals(this.lastSearched)) {
         this.reloadBlocks();
      }

      super.tick();
   }

   private void reloadBlocks() {
      this.blockList
         .updateEntries(
            this.search.getValue().isEmpty()
               ? BuiltInRegistries.BLOCK.stream().filter(removeIgnoredBlocks()).toList()
               : BuiltInRegistries.BLOCK
                  .stream()
                  .filter(removeIgnoredBlocks())
                  .filter(e -> e.getName().getString().toLowerCase().contains(this.search.getValue().toLowerCase()))
                  .toList()
         );
      this.lastSearched = this.search.getValue();
      this.blockList.setScrollAmount(0.0);
   }

   private static Predicate<Block> removeIgnoredBlocks() {
      return block -> !ScanController.blackList.contains(block);
   }

   @Override
   public void renderExtra(GuiGraphicsExtractor graphics, int x, int y, float partialTicks) {
      this.search.extractRenderState(graphics, x, y, partialTicks);
      this.blockList.extractRenderState(graphics, x, y, partialTicks);
   }

   public boolean mouseClicked(MouseButtonEvent mouseButtonEvent, boolean bl) {
      if (this.search.mouseClicked(mouseButtonEvent, bl)) {
         this.setFocused(this.search);
      }

      return super.mouseClicked(mouseButtonEvent, bl);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double mouseXDelta, double mouseYDelta) {
      this.blockList.mouseScrolled(mouseX, mouseY, mouseXDelta, mouseYDelta);
      return super.mouseScrolled(mouseX, mouseY, mouseXDelta, mouseYDelta);
   }

   public class ScrollingBlockList extends ObjectSelectionList<FindBlockScreen.ScrollingBlockList.BlockSlot> {
      static final int SLOT_HEIGHT = 35;

      ScrollingBlockList(int x, int y, int width, int height) {
         super(FindBlockScreen.this.minecraft, width, height, FindBlockScreen.this.height / 2 - height / 2 - 10, 35);
         this.setX(FindBlockScreen.this.getWidth() / 2 - width / 2 + 1);
      }

      public int getRowWidth() {
         return 188;
      }

      protected int scrollBarX() {
         return this.getX() + this.getRowWidth() + 7;
      }

      public void setSelected(@Nullable FindBlockScreen.ScrollingBlockList.BlockSlot entry) {
         if (entry != null) {
            Minecraft.getInstance().gui.setScreen(new ScanConfigureScreen(entry.getBlock(), FindBlockScreen::new));
         }
      }

      void updateEntries(List<Block> blocks) {
         this.clearEntries();
         blocks.forEach(block -> this.addEntry(new FindBlockScreen.ScrollingBlockList.BlockSlot(block, this)));
      }

      public class BlockSlot extends Entry<FindBlockScreen.ScrollingBlockList.BlockSlot> {
         Block block;
         ItemStack stack;
         private final FindBlockScreen.ScrollingBlockList parent;

         public BlockSlot(Block block, FindBlockScreen.ScrollingBlockList parent) {
            this.block = block;
            this.parent = parent;
            this.stack = block.asItem().getDefaultInstance();
         }

         public Block getBlock() {
            return this.block;
         }

         public void extractContent(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, boolean hovering, float partialTicks) {
            Font font = this.parent.minecraft.font;
            Identifier registryName = BuiltInRegistries.BLOCK.getKey(this.block);
            guiGraphics.text(font, this.block.getName().getString(), this.getContentX() + 25, this.getContentY() + 7, Color.WHITE.getRGB());
            guiGraphics.text(font, registryName.getNamespace(), this.getContentX() + 25, this.getContentY() + 17, Color.GRAY.getRGB());
            guiGraphics.item(this.stack, this.getContentX(), this.getContentY() + 7);
         }

         public Component getNarration() {
            return Component.empty();
         }

         public boolean mouseClicked(MouseButtonEvent event, boolean bl) {
            this.parent.setSelected(this);
            return false;
         }
      }
   }
}
