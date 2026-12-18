package fr.zaneriis.dem.mixin;

import fr.zaneriis.dem.edit.EditorController;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void dem$startAttack(CallbackInfoReturnable<Boolean> cir) {
		if (EditorController.get().onAttackPressed()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void dem$continueAttack(boolean down, CallbackInfo ci) {
		if (EditorController.get().isCapturingAttack()) {
			ci.cancel();
		}
	}

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void dem$startUseItem(CallbackInfo ci) {
		if (EditorController.get().onUsePressed()) {
			ci.cancel();
		}
	}
}
