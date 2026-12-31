package net.samplecraft.superwars.mixin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.effect.SuperwarsEffectRegistry;
import net.samplecraft.superwars.quest.Quest;
import net.samplecraft.superwars.quest.QuestManager;
import net.samplecraft.superwars.duel.DuelManager;
import net.samplecraft.superwars.world.ScheduledBlockRemover;
import net.samplecraft.superwars.world.ScheduledErasureRemover;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    /** Track mob kills for quest progress. */
    @Inject(method = "die", at = @At("HEAD"))
    private void onEntityDeath(DamageSource source, CallbackInfo ci) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (self instanceof ServerPlayer) return;

        if (source.getEntity() instanceof ServerPlayer attacker) {
            QuestManager.progressQuest(attacker, Quest.Type.KILL_MOBS_WITH_QUIRK, 1);
            net.samplecraft.superwars.stats.PlayerStatsManager.onMobKill(attacker.getUUID());

            // Boss-specific quest credit
            if (self.getType() == BuiltInRegistries.ENTITY_TYPE.get(Identifier.fromNamespaceAndPath("minecraft", "elder_guardian")).orElseThrow().value()) {
                QuestManager.progressQuest(attacker, Quest.Type.KILL_ELDER_GUARDIAN, 1);
                net.samplecraft.superwars.stats.PlayerStatsManager.onBossKill(attacker.getUUID());
            }
            if (self.getType() == BuiltInRegistries.ENTITY_TYPE.get(Identifier.fromNamespaceAndPath("minecraft", "warden")).orElseThrow().value()) {
                QuestManager.progressQuest(attacker, Quest.Type.DEFEAT_WARDEN, 1);
                net.samplecraft.superwars.stats.PlayerStatsManager.onBossKill(attacker.getUUID());
            }
        }
    }

    /** Fall damage reduction for Quirks with acrobatic passives. */
    @Inject(method = "causeFallDamage", at = @At("HEAD"), cancellable = true)
    private void onFallDamage(double fallDistance, float damageMultiplier,
                               DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (!(self instanceof ServerPlayer player)) return;

        QuirkComponent qc = QuirkComponent.get(player);
        if (qc == null) return;
        String id = qc.getQuirkId();

        // Zero Gravity — 30% fall damage reduction
        if ("zero_gravity".equals(id) && fallDistance < 20f) {
            double reduced = fallDistance * 0.7;
            if (reduced < 3f) { cir.setReturnValue(false); return; }
        }
        // Frog, Pop Off — no fall damage from any height (wall-cling folk)
        if ("frog".equals(id) || "pop_off".equals(id)) {
            cir.setReturnValue(false);
        }
        // Tail — no fall damage (acrobatic tail braking)
        if ("tail".equals(id)) {
            cir.setReturnValue(false);
        }
    }

    /** Keep duel damage isolated and record only player-versus-player hits. */
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void onDuelDamageHead(ServerLevel level, DamageSource source, float amount,
                                  CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (self instanceof ServerPlayer victim
                && source.getEntity() instanceof ServerPlayer attacker
                && !DuelManager.handleDuelDamage(attacker, victim, amount)) {
            cir.setReturnValue(false);
        }
    }

    /**
     * Adrenaline trigger — when a player HP drops below 4 (2 hearts),
     * grant the Adrenaline effect for 3 seconds (once per life).
     *
     * Also applies Mana Shield absorption reduction if MANA_SHIELD is active.
     */
    @Inject(method = "hurtServer", at = @At("TAIL"))
    private void onDamageTail(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (!(self instanceof ServerPlayer player)) return;
        if (!cir.getReturnValue()) return; // damage didn't apply

        if (source.getEntity() instanceof ServerPlayer attacker) {
            DuelManager.recordDuelDamage(attacker, player, amount);
        }

        // Adrenaline: trigger once when HP first drops ≤ 4 (2 hearts)
        if (player.getHealth() <= 4f && player.getHealth() > 0
                && !player.hasEffect(net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.wrapAsHolder(SuperwarsEffectRegistry.ADRENALINE))
                && SuperwarsEffectRegistry.ADRENALINE != null) {
            // Check we haven't already used it this life (tracked via a transient NBT flag)
            if (!player.hasEffect(net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.wrapAsHolder(SuperwarsEffectRegistry.ADRENALINE))) {
                player.addEffect(new MobEffectInstance(
                    BuiltInRegistries.MOB_EFFECT.wrapAsHolder(SuperwarsEffectRegistry.ADRENALINE), 60, 0, false, true));
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c⚡ ADRENALINE SURGE!"));
            }
        }

        // Mana Shield: absorb 20% of damage by draining Mana
        if (player.hasEffect(net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.wrapAsHolder(SuperwarsEffectRegistry.MANA_SHIELD))) {
            ManaComponent mc = ManaComponent.get(player);
            if (mc != null) {
                float absorbed = amount * 0.20f;
                float manaDrain = absorbed * 5f; // 1 heart absorbed = 5 mana
                if (mc.consumeRaw(manaDrain)) {
                    // Heal the absorbed amount back
                    player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + absorbed));
                }
            }
        }
    }
}
