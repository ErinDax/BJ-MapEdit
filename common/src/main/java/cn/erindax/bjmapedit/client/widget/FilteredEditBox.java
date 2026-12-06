package cn.erindax.bjmapedit.client.widget;

import net.minecraft.client.gui.components.EditBox;

import java.util.function.Predicate;

public interface FilteredEditBox {

	void mapedit$setFilter(Predicate<String> filter);

	static void set(EditBox box, Predicate<String> filter) {
		((FilteredEditBox) box).mapedit$setFilter(filter);
	}
}
