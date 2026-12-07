package cn.erindax.bjmapedit.client.widget;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.InputQuirks;

public final class KeyCombos {

	private KeyCombos() {}

	public static boolean shortcut(int modifiers) {
		return (modifiers & InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER) != 0 && (modifiers & InputConstants.MOD_ALT) == 0;
	}

	public static boolean shift(int modifiers) {
		return (modifiers & InputConstants.MOD_SHIFT) != 0;
	}

	public static boolean undo(int keyCode, int modifiers) {
		return shortcut(modifiers) && keyCode == InputConstants.KEY_Z && !shift(modifiers);
	}

	public static boolean redo(int keyCode, int modifiers) {
		return shortcut(modifiers) && (keyCode == InputConstants.KEY_Y || keyCode == InputConstants.KEY_Z && shift(modifiers));
	}
}
