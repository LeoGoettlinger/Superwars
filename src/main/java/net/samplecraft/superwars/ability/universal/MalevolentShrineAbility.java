package net.samplecraft.superwars.ability.universal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.SuperwarsConfig;
import net.samplecraft.superwars.network.SuperwarsNetwork;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;

import java.util.List;

/**
 * Universal Ability: Domain Expansion — Malevolent Shrine (Sukuna, JJK)
 * Continuous slashing damage. Enemies can still move — high risk/reward.
 */
public class MalevolentShrineAbility extends UniversalAbility {

    /** Track active Malevolent Shrine by caster UUID (for StateManager cleanup). */
    public static final java.util.Set<java.util.UUID> ACTIVE_DOMAINS =
        java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    public static final String ID = "malevolent_shrine";

    private static final double[]RADIUS       = {0, 12, 16, 20, 24};
    private static final float[] SLASH_DAMAGE = {0, 2f, 2.5f, 3f, 3.5f};
    private static final int[]   SLASH_RATE   = {0, 16, 14, 12, 10}; // ticks between slashes
    private static final int[]   DURATION     = {0, 100, 120, 140, 160};
    private static final float[] MANA         = {0, 70f, 65f, 60f, 55f};
    private static final int[]   COOLDOWN     = {0, 1800, 1600, 1400, 1200};
    private static final int[]   MP_COST      = {0, 250, 150, 300, 500};

    public MalevolentShrineAbility() {
        super(ID, "Domain Expansion: Malevolent Shrine",
              "Delivers continuous slashing damage. Enemies can still fight back.", 250, 4);
    }

    @Override
    public boolean activate(ServerPlayer player, QuirkComponent component, int upgradeLevel, int held) {
        if (held < 40) {
            player.sendSystemMessage(Component.literal("§eHold 2 seconds to open Malevolent Shrine!"));
            return false;
        }
        if (component.isOnCooldown("ua_" + ID)) return false;
        ManaComponent mana = ManaComponent.get(player);
        if (mana == null || !mana.consume(MANA[upgradeLevel])) {
            player.sendSystemMessage(Component.literal("§bNot enough Mana!"));
            return false;
        }

        ServerLevel world = (net.minecraft.server.level.ServerLevel) player.level();
        ((net.minecraft.server.level.ServerLevel) world).getPlayers(p -> true).stream()
            .filter(p -> p.distanceToSqr(player) <= 2500)
            .forEach(p -> p.sendSystemMessage(Component.literal("§4" + player.getName().getString() + " §fis opening a Domain: §4Malevolent Shrine§f!")));

        ACTIVE_DOMAINS.add(player.getUUID());
        component.setActiveData("ms_ticks", DURATION[upgradeLevel]);
        component.setActiveData("ms_radius", RADIUS[upgradeLevel]);
        component.setActiveData("ms_slash_dmg", SLASH_DAMAGE[upgradeLevel]);
        component.setActiveData("ms_slash_rate", SLASH_RATE[upgradeLevel]);
        component.setActiveData("ms_level", upgradeLevel);
        component.setActiveData("ms_resilience_used", false);

        ParticleUtil.groundCracks(world, player.position(), RADIUS[upgradeLevel], 60);
        SuperwarsNetwork.sendDomainExpansionEffect(player, "malevolent_shrine", (float)RADIUS[upgradeLevel]);

        // BossEvent countdown
        net.samplecraft.superwars.scoreboard.DomainBossBar.create(
            player, "Domain Expansion: Malevolent Shrine",
            DURATION[upgradeLevel], false
        );

        component.setCooldown("ua_" + ID, (int)(COOLDOWN[upgradeLevel] * SuperwarsConfig.get().cooldownMultiplier));
        return true;
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component, int upgradeLevel) {
        Object ticksObj = component.getActiveData("ms_ticks");
        if (!(ticksObj instanceof Integer ticks) || ticks <= 0) {
            ACTIVE_DOMAINS.remove(player.getUUID());
            return;
        }
        component.setActiveData("ms_ticks", ticks - 1);

        ServerLevel world = (net.minecraft.server.level.ServerLevel) player.level();
        double radius = component.getActiveDouble("ms_radius");
        float slashDmg = component.getActiveFloat("ms_slash_dmg");
        int slashRate = component.getActiveInt("ms_slash_rate");

        // Slashes at the configured rate
        if (ticks % slashRate == 0) {
            List<LivingEntity> targets = CombatUtil.getEntitiesInRadius(world, player.position(), radius, player);
            boolean affectsPlayers = SuperwarsConfig.get().malevolentShrineAffectsPlayers;
            for (LivingEntity e : targets) {
                if (!affectsPlayers && e instanceof ServerPlayer) continue;
                CombatUtil.dealDamage(e, player, slashDmg);
                // Dark red slash visual on target
                ParticleUtil.burst(world, e.position().add(0,1,0), 8, ParticleUtil.dust(0.6f,0f,0f,1.5f), 0.3);
            }
            // Slash arcs across the domain
            ParticleUtil.ring(world, player.position(), radius * 0.7, 15, ParticleUtil.dust(0.5f,0f,0f,1.2f), 0.5);
        }

        // Ground cracks ongoing
        if (player.tickCount % 8 == 0)
            ParticleUtil.groundCracks(world, player.position(), radius, 10);

        // Level 4 passive: Sukuna resilience when low HP during shrine
        if (upgradeLevel >= 4) {
            boolean used = (boolean) component.getActiveData("ms_resilience_used");
            if (!used && player.getHealth() < 8f && player.getHealth() > 0) {
                component.setActiveData("ms_resilience_used", true);
                component.setActiveData("ms_resilience_ticks", 60); // 3 seconds
            }
        }

        // Resilience tick
        Object resTicks = component.getActiveData("ms_resilience_ticks");
        if (resTicks instanceof Integer rt && rt > 0) {
            component.setActiveData("ms_resilience_ticks", rt - 1);
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 5, 1, false, false));
            if (player.tickCount % 5 == 0) ParticleUtil.playerAura(world, player, ParticleUtil.dust(0.6f,0f,0f,1.5f), 4);
        }
    }

    @Override public int getMpUpgradeCost(int l) { return l<MP_COST.length?MP_COST[l]:500; }
    @Override public float getManaCost(int l)     { return MANA[Math.min(l,4)]; }
    @Override public int getCooldownTicks(int l)  { return COOLDOWN[Math.min(l,4)]; }
    @Override public float getDamage(int l)        { return SLASH_DAMAGE[Math.min(l,4)]; }
}
