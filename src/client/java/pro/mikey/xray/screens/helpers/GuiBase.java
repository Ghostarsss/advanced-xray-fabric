package pro.mikey.xray.screens.helpers;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import pro.mikey.xray.XRay;

public abstract class GuiBase extends Screen {
   public static final Identifier BG_NORMAL = XRay.assetLocation("gui/bg.png");
   private boolean hasSide;
   private String sideTitle = "";
   private int backgroundWidth = 229;
   private int backgroundHeight = 235;

   public GuiBase(boolean hasSide) {
      super(Component.literal(""));
      this.hasSide = hasSide;
   }

   public abstract void renderExtra(GuiGraphicsExtractor var1, int var2, int var3, float var4);

   public boolean charTyped(CharacterEvent characterEvent) {
      super.charTyped(characterEvent);
      if (characterEvent.codepoint() == 1 && this.minecraft.player != null) {
         this.minecraft.player.closeContainer();
      }

      return false;
   }

   public void extractBackground(GuiGraphicsExtractor guiGraphics) {
      super.extractBackground(guiGraphics);
      int width = this.width;
      int height = this.height;
      if (this.hasSide) {
         guiGraphics.blit(GuiPipeline.TEXTURED, this.getBackground(), width / 2 + 60, height / 2 - 90, 0.0F, 0.0F, 150, 180, 150, 180);
         guiGraphics.blit(
            GuiPipeline.TEXTURED,
            this.getBackground(),
            width / 2 - 150,
            height / 2 - 118,
            0.0F,
            0.0F,
            this.backgroundWidth,
            this.backgroundHeight,
            this.backgroundWidth,
            this.backgroundHeight
         );
         if (this.hasSideTitle()) {
            guiGraphics.text(this.getFontRender(), this.sideTitle, width / 2 + 80, height / 2 - 77, -256);
         }
      }

      if (!this.hasSide) {
         guiGraphics.blit(
            GuiPipeline.TEXTURED,
            this.getBackground(),
            width / 2 - this.backgroundWidth / 2 + 1,
            height / 2 - this.backgroundHeight / 2,
            0.0F,
            0.0F,
            this.backgroundWidth,
            this.backgroundHeight,
            this.backgroundWidth,
            this.backgroundHeight
         );
      }

      if (this.hasTitle()) {
         if (this.hasSide) {
            guiGraphics.text(this.getFontRender(), this.title(), width / 2 - 138, height / 2 - 105, -256);
         } else {
            guiGraphics.text(this.getFontRender(), this.title(), width / 2 - this.backgroundWidth / 2 + 14, height / 2 - this.backgroundHeight / 2 + 13, -256);
         }
      }
   }

   public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
      super.extractRenderState(guiGraphics);
      int x = guiGraphics.mouseX();
      int y = guiGraphics.mouseY();
      float partialTicks = guiGraphics.deltaTracker().getGameTimeDeltaPartialTick(false);
      this.renderExtra(guiGraphics, x, y, partialTicks);

      for (GuiEventListener button : this.children()) {
         if (button instanceof SupportButton && ((SupportButton)button).isHovered()) {
            List<FormattedCharSequence> visualItems = Language.getInstance().getVisualOrder(((SupportButton)button).getSupport());
            List<ClientTooltipComponent> tooltipComponents = new ArrayList<>();

            for (FormattedCharSequence component : visualItems) {
               tooltipComponents.add(ClientTooltipComponent.create(component));
            }

            guiGraphics.tooltip(this.getFontRender(), tooltipComponents, x, y, DefaultTooltipPositioner.INSTANCE, null, 0);
         }
      }
   }

   public Identifier getBackground() {
      return BG_NORMAL;
   }

   public boolean hasTitle() {
      return false;
   }

   public String title() {
      return "";
   }

   private boolean hasSideTitle() {
      return !this.sideTitle.isEmpty();
   }

   protected void setSideTitle(String title) {
      this.sideTitle = title;
   }

   public void setSize(int width, int height) {
      this.backgroundWidth = width;
      this.backgroundHeight = height;
   }

   public Font getFontRender() {
      return this.minecraft.font;
   }

   public int getWidth() {
      return this.width;
   }

   public int getHeight() {
      return this.height;
   }

   public boolean isPauseScreen() {
      return false;
   }
}
