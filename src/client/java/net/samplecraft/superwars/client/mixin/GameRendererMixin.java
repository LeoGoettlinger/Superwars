package net.samplecraft.superwars.client.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.GameRenderer;
import net.samplecraft.superwars.client.animation.AbilityAnimationState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Injects FOV modifications for speed-based abilities (Engine Quirk burst,
 * Full Cowling, etc.) and camera tilt for Chidori dash.
 *
 * FOV is additively modified based on AbilityAnimationState.fovModifier.
 * Camera tilt is applied as a roll offset (where supported by the renderer).
 */
@Environment(EnvType.CLIENT)
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    /**
     * Modify the FOV value to add our speed-based FOV boost.
     * getBaseFov() is called before the FOV is applied to the camera.
     */
    @ModifyVariable(
        method = "getFov(Lnet/minecraft/client/render/Camera;FZ)F",
        at = @At("RETURN"),
        ordinal = 0
    )
    private float modifyFov(float originalFov) {
        if (AbilityAnimationState.fovModifier != 0) {
            return originalFov + AbilityAnimationState.fovModifier;
        }
        return originalFov;
    }
}
