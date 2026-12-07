package cn.erindax.bjmapedit.client.mixin;

import cn.erindax.bjmapedit.client.widget.ImeCaret;
import cn.erindax.bjmapedit.client.widget.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.TextCursorUtils;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiLineEditBox.class)
public abstract class MultiLineEditBoxCursorMixin {

	private static boolean mapedit$ours() {
		Screen s = Minecraft.getInstance().gui.screen();
		return s != null && s.getClass().getName().startsWith("cn.erindax.bjmapedit");
	}

	@Redirect(method = "extractContents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/TextCursorUtils;extractInsertCursor(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V"))
	private void mapedit$shortCaret(GuiGraphicsExtractor g, int x, int y, int color, int height) {
		if (mapedit$ours()) {
			UiTheme.fillInsertCaret(g, x, y - 1, x + 1, y + height, color);
		} else {
			TextCursorUtils.extractInsertCursor(g, x, y, color, height);
		}
	}

	@Inject(method = "extractContents", at = @At("RETURN"))
	private void mapedit$imeCaret(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if (!mapedit$ours()) return;
		MultiLineEditBox self = (MultiLineEditBox) (Object) this;
		if (self.isFocused()) {
			ImeCaret.moveToMultiLine(self, Minecraft.getInstance().font);
		}
	}
}
