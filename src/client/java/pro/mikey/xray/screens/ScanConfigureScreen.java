package pro.mikey.xray.screens;

import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.GridLayout.RowHelper;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;
import pro.mikey.xray.XRay;
import pro.mikey.xray.core.ScanController;
import pro.mikey.xray.core.scanner.BlockScanType;
import pro.mikey.xray.core.scanner.ScanStore;
import pro.mikey.xray.core.scanner.ScanType;
import pro.mikey.xray.screens.helpers.GuiBase;
import pro.mikey.xray.screens.helpers.SliderWidget;

public class ScanConfigureScreen extends GuiBase {
   private static final Identifier TRANSPARENT_BACKGROUND = XRay.assetLocation("gui/transparent-background.png");
   private EditBox oreName;
   private SliderWidget redSlider;
   private SliderWidget greenSlider;
   private SliderWidget blueSlider;
   private SliderWidget alphaSlider;
   private final Block selectBlock;
   private final ItemStack icon;
   private boolean oreNameCleared = false;
   private final Supplier<GuiBase> previousScreenCallback;
   @Nullable
   private ScanType editingType = null;

   public ScanConfigureScreen(Block selectedBlock, Supplier<GuiBase> previousScreenCallback) {
      super(false);
      this.previousScreenCallback = previousScreenCallback;
      this.selectBlock = selectedBlock;
      this.icon = new ItemStack(this.selectBlock, 1);
   }

   public ScanConfigureScreen(ScanType editingType, Supplier<GuiBase> previousScreenCallback) {
      super(false);
      this.previousScreenCallback = previousScreenCallback;
      if (editingType instanceof BlockScanType blockScanType) {
         this.editingType = blockScanType;
         this.selectBlock = blockScanType.block;
         this.icon = new ItemStack(this.selectBlock, 1);
      } else {
         throw new IllegalArgumentException("Editing type must be an instance of BlockScanType");
      }
   }

   public void init() {
      GridLayout layout = new GridLayout();
      layout.columnSpacing(3);
      layout.setPosition(this.getWidth() / 2 - 100, this.getHeight() / 2 + 85);
      RowHelper rowHelper = layout.createRowHelper(3);
      if (this.editingType != null) {
         SpriteIconButton deleteButton = SpriteIconButton.builder(Component.translatable("xray.single.delete"), b -> this.removeBlock(), true)
            .sprite(XRay.id("icon/clear"), 12, 12)
            .size(20, 20)
            .build();
         deleteButton.setTooltip(Tooltip.create(Component.translatable("xray.single.delete")));
         rowHelper.addChild(deleteButton);
      }

      rowHelper.addChild(
         Button.builder(Component.translatable("xray.single.cancel"), b -> Minecraft.getInstance().gui.setScreen(this.previousScreenCallback.get()))
            .size(60, 20)
            .build()
      );
      rowHelper.addChild(Button.builder(Component.translatable(this.editingType != null ? "xray.title.edit" : "xray.single.add"), b -> {
         if (this.editingType != null) {
            this.editBlock();
         } else {
            this.addBlock();
         }
      }).size(this.editingType != null ? 117 : 138, 20).build());
      layout.arrangeElements();
      layout.visitWidgets(x$0 -> this.addRenderableWidget(x$0));
      int defaultColor = -16733953;
      if (this.editingType != null) {
         defaultColor = this.editingType.colorInt;
         if ((defaultColor & 0xFF000000) == 0) {
            defaultColor |= -16777216;
         }
      }

      double alpha = (defaultColor >> 24 & 0xFF) / 255.0;
      double red = (defaultColor >> 16 & 0xFF) / 255.0;
      double green = (defaultColor >> 8 & 0xFF) / 255.0;
      double blue = (defaultColor & 0xFF) / 255.0;
      this.addRenderableWidget(this.redSlider = new SliderWidget(this.getWidth() / 2 - 100, this.getHeight() / 2 - 16, 202, 20, "xray.color.red", red));
      this.addRenderableWidget(this.greenSlider = new SliderWidget(this.getWidth() / 2 - 100, this.getHeight() / 2 + 7, 202, 20, "xray.color.green", green));
      this.addRenderableWidget(this.blueSlider = new SliderWidget(this.getWidth() / 2 - 100, this.getHeight() / 2 + 30, 202, 20, "xray.color.blue", blue));
      this.addRenderableWidget(this.alphaSlider = new SliderWidget(this.getWidth() / 2 - 100, this.getHeight() / 2 + 53, 202, 20, "xray.color.alpha", alpha));
      this.oreName = new EditBox(this.minecraft.font, this.getWidth() / 2 - 100, this.getHeight() / 2 - 70, 202, 20, Component.empty());
      if (this.editingType != null) {
         this.oreName.setValue(this.editingType.name);
      } else {
         this.oreName.setValue(this.selectBlock.getName().getString());
      }

      this.addRenderableWidget(this.oreName);
   }

   private void editBlock() {
      if (this.editingType == null) {
         throw new IllegalStateException("Editing type is not set");
      }

      int color = (int)(this.alphaSlider.getValue() * 255.0) << 24
         | (int)(this.redSlider.getValue() * 255.0) << 16
         | (int)(this.greenSlider.getValue() * 255.0) << 8
         | (int)(this.blueSlider.getValue() * 255.0);
      this.editingType.updateColor(color);
      this.editingType.name = this.oreName.getValue();
      ScanController.INSTANCE.scanStore.save();
      ScanController.INSTANCE.requestBlockFinder(true);
      this.minecraft.gui.setScreen(this.previousScreenCallback.get());
   }

   private void removeBlock() {
      if (this.editingType == null) {
         throw new IllegalStateException("Editing type is not set");
      }

      ScanStore scanStore = ScanController.INSTANCE.scanStore;
      scanStore.removeEntry(this.editingType);
      ScanController.INSTANCE.requestBlockFinder(true);
      this.minecraft.gui.setScreen(this.previousScreenCallback.get());
   }

   private void addBlock() {
      if (this.editingType != null) {
         throw new IllegalStateException("Editing type is already set");
      }

      ScanStore scanStore = ScanController.INSTANCE.scanStore;
      scanStore.addEntry(
         new BlockScanType(
            this.selectBlock,
            this.oreName.getValue(),
            "rgba("
               + (int)(this.redSlider.getValue() * 255.0)
               + ", "
               + (int)(this.greenSlider.getValue() * 255.0)
               + ", "
               + (int)(this.blueSlider.getValue() * 255.0)
               + ", "
               + (int)(this.alphaSlider.getValue() * 255.0)
               + ")",
            scanStore.getNextOrder()
         )
      );
      ScanController.INSTANCE.requestBlockFinder(true);
      this.minecraft.gui.setScreen(new ScanManageScreen());
   }

   public void tick() {
      super.tick();
   }

   @Override
   public void renderExtra(GuiGraphicsExtractor graphics, int x, int y, float partialTicks) {
      graphics.text(this.font, this.selectBlock.getName().getString(), this.getWidth() / 2 - 100, this.getHeight() / 2 - 90, -1);
      graphics.blit(
         RenderPipelines.GUI_TEXTURED, TRANSPARENT_BACKGROUND, this.getWidth() / 2 - 100, this.getHeight() / 2 - 45, 0.0F, 0.0F, 202, 24, 16, 16, -2130706433
      );
      int color = (int)(this.alphaSlider.getValue() * 255.0) << 24
         | (int)(this.redSlider.getValue() * 255.0) << 16
         | (int)(this.greenSlider.getValue() * 255.0) << 8
         | (int)(this.blueSlider.getValue() * 255.0);
      graphics.fill(this.getWidth() / 2 - 100, this.getHeight() / 2 - 45, this.getWidth() / 2 + 2 + 100, this.getHeight() / 2 - 45 + 24, color);
      this.oreName.extractWidgetRenderState(graphics, x, y, partialTicks);
      graphics.item(this.icon, this.getWidth() / 2 + 85, this.getHeight() / 2 - 105);
   }

   public boolean mouseClicked(MouseButtonEvent mouseButtonEvent, boolean bl) {
      if (this.oreName.mouseClicked(mouseButtonEvent, bl)) {
         this.setFocused(this.oreName);
      }

      if (this.oreName.isFocused() && !this.oreNameCleared) {
         this.oreName.setValue("");
         this.oreNameCleared = true;
      }

      if (!this.oreName.isFocused() && this.oreNameCleared && Objects.equals(this.oreName.getValue(), "")) {
         this.oreNameCleared = false;
         this.oreName.setValue(this.selectBlock.getName().getString());
      }

      return super.mouseClicked(mouseButtonEvent, bl);
   }

   @Override
   public boolean hasTitle() {
      return true;
   }

   @Override
   public String title() {
      return I18n.get("xray.title.config", new Object[0]);
   }
}
