package net.samplecraft.superwars.ability.universal;
import net.minecraft.network.chat.Component;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.SuperwarsConfig;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;

import java.util.List;

/**
 * Universal Ability: Rasengan (Naruto)
 * Spiralling blue-white energy sphere projectile.
 * Unlock cost: 100 MP. Levels 1-4.
 */
public class RasenganAbility extends UniversalAbility {

    public static final String ID = "rasengan";

    // [level] = damage in hearts
    private static final float[] DAMAGE     = {0, 5f,  6.5f, 8f,   10f};
    private static final float[] MANA       = {0, 25f, 22f,  20f,  18f};
    private static final int[]   COOLDOWN   = {0, 240, 220,  200,  180}; // ticks
    private static final double[]RADIUS     = {0, 2.0, 2.5,  3.0,  3.5};
    private static final int[]   MP_COST    = {0, 100, 80,  180, 320};   // cumulative unlock + upgrade

    public RasenganAbility() {
        super(ID, "Rasengan", "A spiralling sphere of chakra energy.", 100, 4);
    }

    @Override
    public boolean activate(ServerPlayer player, QuirkComponent component, int upgradeLevel, int held) {
        if (component.isOnCooldown("ua_" + ID)) {
            int rem = component.getCooldownTicks("ua_" + ID);
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cRasengan on cooldown! (" + (rem/20) + "s)"));
            return false;
        }

        ManaComponent mana = ManaComponent.get(player);
        float cost = MANA[upgradeLevel] * (1f - SuperwarsConfig.get().universalAbilityDamageMultiplier * 0.0f);
        if (mana == null || !mana.consume(cost)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§bNot enough Mana for Rasengan!"));
            return false;
        }

        ServerLevel world = (net.minecraft.server.level.ServerLevel) player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        boolean fullyCharged = held >= 20; // 1 second hold

        // Impact point
        Vec3 impact = eye.add(look.scale(15));
        double radius = RADIUS[upgradeLevel] * (fullyCharged ? 2.0 : 1.0);
        float dmg = DAMAGE[upgradeLevel] * SuperwarsConfig.get().universalAbilityDamageMultiplier;

        List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(world, impact, radius, player);
        for (LivingEntity e : hits) {
            CombatUtil.dealDamage(e, player, dmg);
            CombatUtil.knockback(e, impact, 1.5);
            if (upgradeLevel >= 4) {
                CombatUtil.applyEffect(e, MobEffects.SLOWNESS, CombatUtil.scaleCC(2, e instanceof ServerPlayer), 1);
            }
        }

        // Charge visual: blue-white spiral particle trail
        ParticleUtil.beam(world, eye, impact, 0.25, ParticleUtil.dust(0.3f, 0.6f, 1f, 1.5f));
        ParticleUtil.risingSpiral(world, impact, radius, 50, ParticleUtil.dust(0.5f, 0.8f, 1f, 1.5f), 1.5);
        ParticleUtil.sphere(world, impact, radius, 40, ParticleTypes.CLOUD);

        if (fullyCharged) {
            // Double radius burst
            ParticleUtil.shockwave(world, impact, radius, 4, ParticleUtil.dust(0.3f,0.6f,1f,2f));
            // Stun 1 second at fully charged
            for (LivingEntity e : hits)
                CombatUtil.root(e, CombatUtil.scaleCC(1, e instanceof ServerPlayer));
        }

        component.setCooldown("ua_" + ID, (int)(COOLDOWN[upgradeLevel] * SuperwarsConfig.get().cooldownMultiplier));
        return true;
    }

    @Override
    public int getMpUpgradeCost(int toLevel) {
        return toLevel < MP_COST.length ? MP_COST[toLevel] : 320;
    }

    @Override
    public float getManaCost(int level) { return MANA[Math.min(level, 4)]; }

    @Override
    public int getCooldownTicks(int level) { return COOLDOWN[Math.min(level, 4)]; }

    @Override
    public float getDamage(int level) { return DAMAGE[Math.min(level, 4)]; }
}
