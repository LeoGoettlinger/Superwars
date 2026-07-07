package net.samplecraft.superwars.client.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.player.LocalPlayer;
import net.samplecraft.superwars.client.state.ClientState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client-side player entity mixin for Superwars effects. */
@Environment(EnvType.CLIENT)
@Mixin(LocalPlayer.class)
public abstract class ClientPlayerEntityMixin {

    /**
     * When the client tries to use an ability and mana is locked out,
     * trigger the red flash HUD indicator.
     */
    @Inject(method = "isCamera", at = @At("HEAD"))
    private void checkManaFlash(CallbackInfoReturnable<Boolean> cir) {
        if (ClientState.manaLocked) {
            ClientState.manaBarFlashTimer = 0.5f;
        }
    }
}
