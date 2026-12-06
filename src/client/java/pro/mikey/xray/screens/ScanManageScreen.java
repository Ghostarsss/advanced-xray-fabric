package pro.mikey.xray.screens;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button.OnPress;
import net.minecraft.client.gui.components.ContainerObjectSelectionList.Entry;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.EqualSpacingLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.layouts.SpacerElement;
import net.minecraft.client.gui.layouts.EqualSpacingLayout.Orientation;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import pro.mikey.xray.XRay;
import pro.mikey.xray.core.ScanController;
import pro.mikey.xray.core.scanner.BlockScanType;
import pro.mikey.xray.core.scanner.ScanStore;
import pro.mikey.xray.core.scanner.ScanType;
import pro.mikey.xray.screens.helpers.GuiBase;
import pro.mikey.xray.screens.helpers.SupportButton;
import pro.mikey.xray.utils.Utils;

public class ScanManageScreen extends GuiBase {
   private static final Identifier EDIT_ICON = XRay.id("icon/edit");
   private Button distButtons;
   private EditBox search;
   private String lastSearch = "";
   private ScanManageScreen.ScanEntryScroller scrollList;

   public ScanManageScreen() {
      super(true);
      ScanStore scanStore = ScanController.INSTANCE.scanStore;
      if (scanStore.categories().isEmpty()) {
         scanStore.createDefaultCategories();
      }
   }

   public void init() {
      assert this.minecraft != null;
      if (this.minecraft.player != null) {
         this.children().clear();
         this.scrollList = new ScanManageScreen.ScanEntryScroller(this.getWidth() / 2 - 137, this.getHeight() / 2 - 82, 201, 185);
         this.addRenderableWidget(this.scrollList);
         this.search = new EditBox(this.getFontRender(), this.getWidth() / 2 - 137, this.getHeight() / 2 - 105, 202, 18, Component.empty());
         this.search.setCanLoseFocus(true);
         this.addRenderableWidget(this.search);
         LinearLayout panel = LinearLayout.vertical().spacing(2);
         EqualSpacingLayout icons = (EqualSpacingLayout)panel.addChild(new EqualSpacingLayout(120, 20, Orientation.HORIZONTAL));
         icons.addChild(iconButton("reset", "xray.single.reset", "xray.tooltips.reset_defaults", btn -> this.confirmResetToDefaults()));
         icons.addChild(iconButton("clear", "xray.single.clear_all", "xray.tooltips.clear_all", btn -> this.confirmClearAll()));
         icons.addChild(iconButton("close", "xray.single.close", "xray.single.close", btn -> this.onClose()));
         panel.addChild(SpacerElement.height(18));
         panel.addChild(
            Button.builder(Component.translatable("xray.input.add"), btn -> this.minecraft.gui.setScreen(new FindBlockScreen()))
               .size(120, 20)
               .tooltip(Tooltip.create(Component.translatable("xray.tooltips.add_block")))
               .build()
         );
         panel.addChild(
            Button.builder(
                  Component.translatable("xray.input.add_hand"),
                  btn -> {
                     ItemStack handItem = this.minecraft.player.getItemInHand(InteractionHand.MAIN_HAND);
                     if (!(handItem.getItem() instanceof BlockItem)) {
                        this.minecraft
                           .player
                           .sendSystemMessage(
                              Component.literal(
                                 "[XRay] " + Component.translatable("xray.message.invalid_hand", new Object[]{Utils.safeItemStackName(handItem).getString()})
                              )
                           );
                        this.onClose();
                     } else {
                        this.minecraft.gui.setScreen(new ScanConfigureScreen(((BlockItem)handItem.getItem()).getBlock(), ScanManageScreen::new));
                     }
                  }
               )
               .size(120, 20)
               .tooltip(Tooltip.create(Component.translatable("xray.tooltips.add_block_in_hand")))
               .build()
         );
         panel.addChild(
            Button.builder(
                  Component.translatable("xray.input.add_look"),
                  btn -> {
                     Player player = this.minecraft.player;
                     if (this.minecraft.level != null && player != null) {
                        try {
                           Vec3 look = player.getLookAngle();
                           Vec3 start = player.getEyePosition();
                           Vec3 end = new Vec3(start.x + look.x * 100.0, start.y + look.y * 100.0, start.z + look.z * 100.0);
                           ClipContext context = new ClipContext(start, end, Block.OUTLINE, Fluid.NONE, player);
                           BlockHitResult result = this.minecraft.level.clip(context);
                           if (result.getType() == Type.BLOCK) {
                              net.minecraft.world.level.block.Block lookingAt = this.minecraft.level.getBlockState(result.getBlockPos()).getBlock();
                              this.minecraft.gui.setScreen(new ScanConfigureScreen(lookingAt, ScanManageScreen::new));
                           } else {
                              player.sendSystemMessage(Component.literal("[XRay] " + I18n.get("xray.message.nothing_infront", new Object[0])));
                              this.onClose();
                           }
                        } catch (NullPointerException ex) {
                           player.sendSystemMessage(Component.literal("[XRay] " + I18n.get("xray.message.thats_odd", new Object[0])));
                           this.onClose();
                        }
                     }
                  }
               )
               .size(120, 20)
               .tooltip(Tooltip.create(Component.translatable("xray.tooltips.add_block_looking_at")))
               .build()
         );
         panel.addChild(Button.builder(Component.translatable("xray.input.show-lava", new Object[]{ScanController.INSTANCE.isLavaActive()}), btn -> {
            ScanController.INSTANCE.toggleLava();
            btn.setMessage(Component.translatable("xray.input.show-lava", new Object[]{ScanController.INSTANCE.isLavaActive()}));
         }).size(120, 20).tooltip(Tooltip.create(Component.translatable("xray.tooltips.show_lava"))).build());
         this.distButtons = (Button)panel.addChild(
            Button.builder(Component.translatable("xray.input.distance", new Object[]{ScanController.INSTANCE.getVisualRadius()}), btn -> {
               ScanController.INSTANCE.incrementCurrentDist();
               btn.setMessage(Component.translatable("xray.input.distance", new Object[]{ScanController.INSTANCE.getVisualRadius()}));
            }).size(120, 20).tooltip(Tooltip.create(Component.translatable("xray.tooltips.distance"))).build(), s -> s.paddingTop(8)
         );
         panel.setPosition(this.getWidth() / 2 + 79, this.getHeight() / 2 - 80);
         panel.arrangeElements();
         panel.visitWidgets(x$0 -> this.addRenderableWidget(x$0));
      }
   }

   private static SpriteIconButton iconButton(String icon, String labelKey, String tooltipKey, OnPress onPress) {
      SpriteIconButton button = SpriteIconButton.builder(Component.translatable(labelKey), onPress, true)
         .sprite(XRay.id("icon/" + icon), 12, 12)
         .size(38, 20)
         .build();
      button.setTooltip(Tooltip.create(Component.translatable(tooltipKey)));
      return button;
   }

   private void confirmResetToDefaults() {
      this.minecraft
         .gui
         .setScreen(
            new ConfirmScreen(
               confirmed -> {
                  if (confirmed) {
                     ScanController.INSTANCE.scanStore.resetToDefaults();
                     ScanController.INSTANCE.requestBlockFinder(true);
                  }

                  this.minecraft.gui.setScreen(new ScanManageScreen());
               },
               Component.translatable("xray.confirm.reset_defaults.title"),
               Component.translatable("xray.confirm.reset_defaults.body"),
               Component.translatable("xray.confirm.reset_defaults.confirm"),
               CommonComponents.GUI_CANCEL
            )
         );
   }

   private void confirmClearAll() {
      this.minecraft
         .gui
         .setScreen(
            new ConfirmScreen(
               confirmed -> {
                  if (confirmed) {
                     ScanController.INSTANCE.scanStore.clearEntries();
                     ScanController.INSTANCE.requestBlockFinder(true);
                  }

                  this.minecraft.gui.setScreen(new ScanManageScreen());
               },
               Component.translatable("xray.confirm.clear_all.title"),
               Component.translatable("xray.confirm.clear_all.body"),
               Component.translatable("xray.confirm.clear_all.confirm"),
               CommonComponents.GUI_CANCEL
            )
         );
   }

   public boolean keyPressed(KeyEvent keyEvent) {
      if (!this.search.isFocused() && XRay.OPEN_GUI_KEY.matches(keyEvent)) {
         this.onClose();
         return true;
      } else {
         return super.keyPressed(keyEvent);
      }
   }

   private void updateSearch() {
      if (!this.lastSearch.equals(this.search.getValue())) {
         this.scrollList.updateEntries();
         this.lastSearch = this.search.getValue();
      }
   }

   public void tick() {
      super.tick();
      this.updateSearch();
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean bl) {
      if (this.search.mouseClicked(event, bl)) {
         this.setFocused(this.search);
      }

      if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && this.distButtons.isMouseOver(event.x(), event.y())) {
         ScanController.INSTANCE.decrementCurrentDist();
         this.distButtons.setMessage(Component.translatable("xray.input.distance", new Object[]{ScanController.INSTANCE.getVisualRadius()}));
         this.distButtons.playDownSound(Minecraft.getInstance().getSoundManager());
      }

      return super.mouseClicked(event, bl);
   }

   @Override
   public void renderExtra(GuiGraphicsExtractor graphics, int x, int y, float partialTicks) {
      if (!this.search.isFocused() && this.search.getValue().isEmpty()) {
         graphics.text(
            this.getFontRender(), I18n.get("xray.single.search", new Object[0]), this.getWidth() / 2 - 130, this.getHeight() / 2 - 101, Color.GRAY.getRGB()
         );
      }
   }

   public void removed() {
      ScanController.INSTANCE.requestBlockFinder(true);
      super.removed();
   }

   class ScanEntryScroller extends ContainerObjectSelectionList<ScanManageScreen.ScanEntryScroller.ScanSlot> {
      static final int SLOT_HEIGHT = 24;

      ScanEntryScroller(int x, int y, int width, int height) {
         super(ScanManageScreen.this.minecraft, width, height, y, 24);
         this.setX(x);
         this.updateEntries();
      }

      public int getRowLeft() {
         return this.getX();
      }

      public int getRowWidth() {
         return this.getWidth() - this.scrollbarWidth() - 2;
      }

      protected int scrollBarX() {
         return this.getRowRight() + 2;
      }

      protected void extractListBackground(GuiGraphicsExtractor graphics) {
      }

      protected void extractListSeparators(GuiGraphicsExtractor graphics) {
      }

      void updateEntries() {
         this.clearEntries();
         String searchString = ScanManageScreen.this.search == null ? "" : ScanManageScreen.this.search.getValue().toLowerCase();
         ScanStore scanStore = ScanController.INSTANCE.scanStore;
         Optional<ScanStore.Category> entries = scanStore.categories().stream().findFirst();
         if (!entries.isEmpty()) {
            List<ScanType> scanTargets = new ArrayList<>(entries.get().entries());
            scanTargets.sort(Comparator.comparing(ScanType::order));

            for (ScanType category : scanTargets) {
               if (searchString.isEmpty() || category.name().toLowerCase().contains(searchString)) {
                  this.addEntry(new ScanManageScreen.ScanEntryScroller.ScanSlot(category));
               }
            }
         }
      }

      class ScanSlot extends Entry<ScanManageScreen.ScanEntryScroller.ScanSlot> {
         private static final int INSET = 3;
         private static final int SWATCH_SIZE = 20;
         private final ScanType entry;
         private final ItemStack icon;
         private final Checkbox enabledBox;
         private final SpriteIconButton editButton;

         ScanSlot(ScanType entry) {
            this.entry = entry;
            this.icon = entry instanceof BlockScanType blockScanType ? new ItemStack(blockScanType.block) : ItemStack.EMPTY;
            this.enabledBox = Checkbox.builder(Component.empty(), ScanEntryScroller.this.minecraft.font)
               .maxWidth(Checkbox.getBoxSize(ScanEntryScroller.this.minecraft.font))
               .selected(entry.enabled())
               .onValueChange((box, enabled) -> {
                  this.entry.enabled = enabled;
                  ScanController.INSTANCE.scanStore.save();
               })
               .build();
            this.enabledBox.setMessage(Component.literal(entry.name()));
            this.editButton = SpriteIconButton.builder(Component.translatable("xray.tooltips.edit_entry"), btn -> this.edit(), true)
               .sprite(ScanManageScreen.EDIT_ICON, 12, 12)
               .size(18, 18)
               .narration(narration -> Component.translatable("xray.narration.edit_entry", new Object[]{entry.name()}))
               .build();
            this.editButton.setTooltip(Tooltip.create(Component.translatable("xray.tooltips.edit_entry")));
         }

         private void edit() {
            if (this.entry instanceof BlockScanType) {
               ScanEntryScroller.this.minecraft.gui.setScreen(new ScanConfigureScreen(this.entry, ScanManageScreen::new));
            } else if (ScanEntryScroller.this.minecraft.player != null) {
               ScanEntryScroller.this.minecraft.player.sendSystemMessage(
                  Component.literal("[XRay] " + I18n.get("xray.message.tag_edit_unsupported", new Object[0]))
               );
            }
         }

         public void extractContent(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, boolean hovering, float partialTicks) {
            int left = this.getContentX();
            int right = this.getContentRight() - 3;
            int middle = this.getContentYMiddle();
            int swatchY = middle - 10;
            guiGraphics.fill(left, swatchY, left + 20, swatchY + 20, -16777216);
            guiGraphics.fill(left + 1, swatchY + 1, left + 20 - 1, swatchY + 20 - 1, 0xFF000000 | this.entry.colorInt());
            guiGraphics.item(this.icon, left + 2, swatchY + 2);
            this.enabledBox.setPosition(right - this.enabledBox.getWidth(), middle - this.enabledBox.getHeight() / 2);
            this.editButton.setPosition(this.enabledBox.getX() - 3 - this.editButton.getWidth(), middle - this.editButton.getHeight() / 2);
            int nameLeft = left + 20 + 5;
            int nameRight = this.editButton.getX() - 4;
            Component name = Component.literal(this.entry.name()).withStyle(this.entry.enabled() ? ChatFormatting.WHITE : ChatFormatting.GRAY);
            guiGraphics.textRenderer().acceptScrolling(name, nameLeft, nameLeft, nameRight, this.getContentY(), this.getContentBottom());
            this.editButton.extractRenderState(guiGraphics, mouseX, mouseY, partialTicks);
            this.enabledBox.extractRenderState(guiGraphics, mouseX, mouseY, partialTicks);
         }

         public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (super.mouseClicked(event, doubleClick)) {
               return true;
            }

            if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
               return false;
            }

            AbstractWidget.playButtonClickSound(ScanEntryScroller.this.minecraft.getSoundManager());
            if (event.hasShiftDown()) {
               this.edit();
            } else {
               this.enabledBox.onPress(event);
            }

            return true;
         }

         public List<? extends GuiEventListener> children() {
            return List.of(this.editButton, this.enabledBox);
         }

         public List<? extends NarratableEntry> narratables() {
            return List.of(this.editButton, this.enabledBox);
         }
      }
   }

   static final class SupportButtonInner extends SupportButton {
      public SupportButtonInner(int widthIn, int heightIn, int width, int height, Component text, String i18nKey, OnPress onPress) {
         super(widthIn, heightIn, width, height, text, Component.translatable(i18nKey), onPress);
      }
   }
}
