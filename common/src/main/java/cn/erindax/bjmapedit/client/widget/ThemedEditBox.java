package cn.erindax.bjmapedit.client.widget;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

public class ThemedEditBox extends EditBox {


	public ThemedEditBox(Font font, int x, int y, int w, int h, Component message) {
		super(font, x, y, w, h, message);
		style(this);
	}

	public static void style(EditBox box) {
		box.setBordered(false);
		box.setTextColor(UiTheme.cInputText());
		box.setTextColorUneditable(0xFFBBBBBB);
		box.setMaxLength(32767);
	}

	public static void renderBackground(GuiGraphicsExtractor g, EditBox box) {
		if (!box.isVisible()) return;
		UiTheme.drawInputWell(g, box.getX(), box.getY(), box.getWidth(), box.getHeight(), box.isFocused());
	}

	@Override
	public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		renderBackground(g, this);
		super.extractWidgetRenderState(g, mouseX, mouseY, partialTick);
	}
}
