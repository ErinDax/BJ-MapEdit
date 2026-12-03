package cn.erindax.bjmapedit.client.mixin;

import cn.erindax.bjmapedit.client.widget.CameraTool;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerCamWandMixin {
	@Inject(method = "drop", at = @At("HEAD"), cancellable = true)
	private void mapedit$camWandDrop(boolean fullStack, CallbackInfoReturnable<Boolean> cir) {
		if (CameraTool.onDrop(Minecraft.getInstance())) cir.setReturnValue(false);
	}
}
