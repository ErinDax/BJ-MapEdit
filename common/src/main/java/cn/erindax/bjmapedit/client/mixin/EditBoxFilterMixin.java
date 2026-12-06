package cn.erindax.bjmapedit.client.mixin;

import cn.erindax.bjmapedit.client.widget.FilteredEditBox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.StringUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Predicate;

@Mixin(EditBox.class)
public abstract class EditBoxFilterMixin implements FilteredEditBox {

	@Shadow private String value;
	@Shadow private int cursorPos;
	@Shadow private int highlightPos;
	@Shadow private int maxLength;

	@Unique
	private Predicate<String> mapedit$filter;

	@Override
	public void mapedit$setFilter(Predicate<String> filter) {
		this.mapedit$filter = filter;
	}

	@Inject(method = "setValue", at = @At("HEAD"), cancellable = true)
	private void mapedit$filterSetValue(String text, CallbackInfo ci) {
		if (this.mapedit$filter != null && !this.mapedit$filter.test(text)) ci.cancel();
	}

	@Inject(method = "insertText", at = @At("HEAD"), cancellable = true)
	private void mapedit$filterInsert(String text, CallbackInfo ci) {
		if (this.mapedit$filter == null) return;
		int start = Math.min(this.cursorPos, this.highlightPos);
		int end = Math.max(this.cursorPos, this.highlightPos);
		int room = this.maxLength - this.value.length() - (start - end);
		if (room <= 0) return;
		String add = StringUtil.filterText(text);
		if (room < add.length()) {
			if (Character.isHighSurrogate(add.charAt(room - 1))) room--;
			add = add.substring(0, room);
		}
		String next = new StringBuilder(this.value).replace(start, end, add).toString();
		if (!this.mapedit$filter.test(next)) ci.cancel();
	}

	@Inject(method = "deleteCharsToPos", at = @At("HEAD"), cancellable = true)
	private void mapedit$filterDelete(int pos, CallbackInfo ci) {
		if (this.mapedit$filter == null || this.value.isEmpty() || this.highlightPos != this.cursorPos) return;
		int start = Math.min(pos, this.cursorPos);
		int end = Math.max(pos, this.cursorPos);
		if (start == end) return;
		String next = new StringBuilder(this.value).delete(start, end).toString();
		if (!this.mapedit$filter.test(next)) ci.cancel();
	}
}
