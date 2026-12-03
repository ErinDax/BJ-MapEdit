package cn.erindax.bjmapedit.client.mixin;

import cn.erindax.bjmapedit.client.widget.CameraTool;
import cn.erindax.bjmapedit.client.widget.StructWand;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftWandMixin {
	@Shadow
	private int rightClickDelay;

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void mapedit$wandUse(CallbackInfo ci) {
		if (StructWand.onUse((Minecraft) (Object) this) || CameraTool.onUse((Minecraft) (Object) this)) {
			this.rightClickDelay = 4;
			ci.cancel();
		}
	}

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void mapedit$wandAttack(CallbackInfoReturnable<Boolean> cir) {
		if (StructWand.holding((Minecraft) (Object) this)) cir.setReturnValue(false);
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void mapedit$wandMine(boolean leftClick, CallbackInfo ci) {
		if (StructWand.holding((Minecraft) (Object) this)) ci.cancel();
	}
}
