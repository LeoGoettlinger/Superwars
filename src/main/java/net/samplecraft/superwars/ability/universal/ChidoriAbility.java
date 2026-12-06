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

/** Universal Ability: Chidori (Naruto) — lightning-charged dash thrust */
public class ChidoriAbility extends UniversalAbility {

    public static final String ID = "chidori";

    private static final float[] DAMAGE   = {0, 7f, 9f, 11f, 13f};
    private static final float[] MANA     = {0, 30f, 27f, 24f, 21f};
    private static final int[]   COOLDOWN = {0, 300, 280, 240, 200};
    private static final double[]RANGE    = {0, 5.0, 6.0, 7.0, 8.0};
    private static final int[]   MP_COST  = {0, 100, 80, 180, 320};

    public ChidoriAbility() {
        super(ID, "Chidori", "A lightning-charged thrust dash attack.", 100, 4);
    }

    @Override
    public boolean activate(ServerPlayer player, QuirkComponent component, int upgradeLevel, int held) {
        if (held < 15) { // must hold 0.75s
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§eCharge Chidori first (hold 0.75s)!"));
            return false;
        }
        if (component.isOnCooldown("ua_" + ID)) return false;

        ManaComponent mana = ManaComponent.get(player);
        if (mana == null || !mana.consume(MANA[upgradeLevel])) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§bNot enough Mana!"));
            return false;
        }

        ServerLevel world = (net.minecraft.server.level.ServerLevel) player.level();
        Vec3 look = player.getLookAngle().normalize();
        double dashRange = RANGE[upgradeLevel];

        // Dash player forward
        player.setDeltaMovement(look.scale(2.0));
        player.syncVelocity = true;
        component.setActiveData("chidori_dash_ticks", (int)(dashRange / 2));
        component.setActiveData("chidori_dash_look", look);
        component.setActiveData("chidori_dash_dmg", DAMAGE[upgradeLevel] * SuperwarsConfig.get().universalAbilityDamageMultiplier);
        component.setActiveData("chidori_dash_level", upgradeLevel);

        // Charge visual
        ParticleUtil.playerAura(world, player, ParticleTypes.ELECTRIC_SPARK, 30);
        ParticleUtil.playerAura(world, player, ParticleUtil.dust(1f,1f,0.3f,1.5f), 20);

        component.setCooldown("ua_" + ID, (int)(COOLDOWN[upgradeLevel] * SuperwarsConfig.get().cooldownMultiplier));
        return true;
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component, int upgradeLevel) {
        Object dashTicks = component.getActiveData("chidori_dash_ticks");
        if (!(dashTicks instanceof Integer t) || t <= 0) return;
        component.setActiveData("chidori_dash_ticks", t - 1);

        ServerLevel world = (net.minecraft.server.level.ServerLevel) player.level();
        float dmg = (float)(double)component.getActiveData("chidori_dash_dmg");
        int lvl = (int)component.getActiveData("chidori_dash_level");

        // Check collision each tick
        List<LivingEntity> nearby = CombatUtil.getEntitiesInRadius(world, player.position(), 1.5, player);
        if (!nearby.isEmpty()) {
            for (LivingEntity e : nearby) {
                CombatUtil.dealDamage(e, player, dmg);
                if (lvl >= 3) CombatUtil.applyEffect(e, MobEffects.SLOWNESS, CombatUtil.scaleCC(2, e instanceof ServerPlayer), 3);
                if (lvl >= 4) CombatUtil.applyEffect(e, MobEffects.WEAKNESS, 3, 0);
            }
            component.clearActiveData("chidori_dash_ticks");
            // Impact flash
            ParticleUtil.burst(world, player.position(), 40, ParticleTypes.ELECTRIC_SPARK, 0.5);
        }

        // Trail particles
        if (player.tickCount % 2 == 0)
            ParticleUtil.playerAura(world, player, ParticleTypes.ELECTRIC_SPARK, 5);

        // Miss — residual lightning at endpoint
        if (t == 1 && nearby.isEmpty()) {
            ParticleUtil.sphere(world, player.position(), 1, 20, ParticleTypes.ELECTRIC_SPARK);
            // Deal 4 hearts in 1-block radius (miss fallback)
            CombatUtil.getEntitiesInRadius(world, player.position(), 1, player)
                .forEach(e -> CombatUtil.dealDamage(e, player, 4));
        }
    }

    @Override public int getMpUpgradeCost(int l) { return l<MP_COST.length?MP_COST[l]:320; }
    @Override public float getManaCost(int l)     { return MANA[Math.min(l,4)]; }
    @Override public int getCooldownTicks(int l)  { return COOLDOWN[Math.min(l,4)]; }
    @Override public float getDamage(int l)        { return DAMAGE[Math.min(l,4)]; }
}
