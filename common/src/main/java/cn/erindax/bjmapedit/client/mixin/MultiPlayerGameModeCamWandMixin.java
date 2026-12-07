package cn.erindax.bjmapedit.client.mixin;

import cn.erindax.bjmapedit.client.widget.CameraTool;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeCamWandMixin {
	@Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
	private void mapedit$camWandDrop(LocalPlayer player, boolean all, CallbackInfo ci) {
		if (CameraTool.onDrop(Minecraft.getInstance())) ci.cancel();
	}
}