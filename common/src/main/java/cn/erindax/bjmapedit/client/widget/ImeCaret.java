package cn.erindax.bjmapedit.client.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;

public final class ImeCaret {
	private ImeCaret() {}

	public static void enable() {
		Minecraft mc = Minecraft.getInstance();
		Screen screen = mc.gui.screen();
		if (screen != null) mc.textInputManager().startTextInput(screen);
	}

	public static void moveTo(int guiX, int guiY) {
		enable();
	}

	public static void moveToEditBox(EditBox box) {
		if (box == null || !box.isFocused() || !box.isVisible()) return;
		moveTo(box.getX(), box.getY() + box.getHeight());
	}

	public static void moveToMultiLine(MultiLineEditBox box, Font font) {
		if (box == null || !box.isFocused() || !box.active) return;
		moveTo(box.getX(), box.getY() + Math.min(24, box.getHeight()));
	}
}