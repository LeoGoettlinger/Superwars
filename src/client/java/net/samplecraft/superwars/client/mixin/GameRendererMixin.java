package net.samplecraft.superwars.client.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Camera;
import net.samplecraft.superwars.client.animation.AbilityAnimationState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the active ability's speed-based FOV modifier to the current camera. */
@Environment(EnvType.CLIENT)
@Mixin(Camera.class)
public abstract class GameRendererMixin {

    @Inject(method = "getFov()F", at = @At("RETURN"), cancellable = true)
    private void superwars$modifyFov(CallbackInfoReturnable<Float> cir) {
        if (AbilityAnimationState.fovModifier != 0) {
            cir.setReturnValue(cir.getReturnValue() + AbilityAnimationState.fovModifier);
        }
    }
}
