package pro.mikey.xray.screens.helpers;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

public class SliderWidget extends AbstractSliderButton {
   private final String messageKey;

   public SliderWidget(int x, int y, int width, int height, String messageKey, double initialValue) {
      super(x, y, width, height, Component.translatable(messageKey, new Object[]{(int)(initialValue * 255.0)}), initialValue);
      this.messageKey = messageKey;
   }

   protected void updateMessage() {
      this.setMessage(Component.translatable(this.messageKey, new Object[]{(int)(this.value * 255.0)}));
   }

   protected void applyValue() {
   }

   public double getValue() {
      return this.value;
   }
}
