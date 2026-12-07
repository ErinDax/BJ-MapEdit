package cn.erindax.bjmapedit.client.mixin;

import cn.erindax.bjmapedit.client.widget.ImeCaret;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GuiImeMixin {

	@Inject(method = "setScreen", at = @At("RETURN"))
	private void mapedit$enableIme(Screen screen, CallbackInfo ci) {
		Screen now = ((Gui) (Object) this).screen();
		if (now != null && now.getClass().getName().startsWith("cn.erindax.bjmapedit")) {
			ImeCaret.enable();
		}
	}
}