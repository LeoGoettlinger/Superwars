package net.samplecraft.superwars.client.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.samplecraft.superwars.client.animation.AbilityAnimationState;
import net.samplecraft.superwars.client.state.ClientState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Minimal HUD mixin — the full overlay rendering is now handled by
 * HudRenderCallback in SuperwarsClient (DomainExpansionOverlay, ManaHud, etc.)
 *
 * This mixin only handles things that MUST inject into the vanilla render cycle
 * (like camera tilt modifications and shake offsets that interact with vanilla rendering).
 */
@Environment(EnvType.CLIENT)
@Mixin(Gui.class)
public abstract class InGameHudMixin {

    /**
     * We previously rendered the white-wash here; it's now handled by
     * DomainExpansionOverlay via HudRenderCallback. This method is kept
     * as a hook point for future vanilla HUD modifications.
     */
    @Inject(method = "render", at = @At("TAIL"))
    private void onRenderTail(GuiGraphics ctx, DeltaTracker tickCounter, CallbackInfo ci) {
        // Mana lockout: flash the health bar area red (subtle pulsing)
        if (ClientState.manaLocked && ClientState.manaBarFlashTimer > 0) {
            int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
            // Just a tiny red tint at the bottom of the screen (where the mana bar is)
            int alpha = (int)(ClientState.manaBarFlashTimer * 60);
            ctx.fill(sw/2 + 10, sh - 33, sw/2 + 91, sh - 28, (alpha << 24) | 0xFF2222);
        }
    }
}
