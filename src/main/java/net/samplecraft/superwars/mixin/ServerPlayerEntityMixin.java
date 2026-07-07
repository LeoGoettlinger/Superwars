package net.samplecraft.superwars.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.SuperwarsConfig;
import net.samplecraft.superwars.quest.Quest;
import net.samplecraft.superwars.quest.QuestManager;
import net.samplecraft.superwars.quirk.impl.ErasureQuirk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerEntityMixin {

    /** On player death: restore Mana to 50% and clear erasure. */
    @Inject(method = "die", at = @At("HEAD"))
    private void die(DamageSource source, CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer)(Object)this;
        ManaComponent mana = ManaComponent.get(self);
        if (mana != null) {
            mana.restoreToPercent(SuperwarsConfig.get().manaOnRespawnPercent / 100f);
        }
        // Clear any active erasure
        ErasureQuirk.ERASED_PLAYERS.remove(self.getUUID());
    }

    /** When player sleeps: restore mana to full if configured. */
    @Inject(method = "startSleepInBed", at = @At("TAIL"), require = 0)
    private void onSleep(net.minecraft.core.BlockPos pos, CallbackInfo ci) {
        if (!SuperwarsConfig.get().sleepRestoresMana) return;
        ServerPlayer self = (ServerPlayer)(Object)this;
        ManaComponent mana = ManaComponent.get(self);
        if (mana != null) mana.restoreFull();
    }
}
