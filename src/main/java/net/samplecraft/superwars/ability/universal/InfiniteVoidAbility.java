package net.samplecraft.superwars.ability.universal;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.SuperwarsConfig;
import net.samplecraft.superwars.network.SuperwarsNetwork;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;

import java.util.List;
import java.util.UUID;

/**
 * Universal Ability: Domain Expansion — Infinite Void (Gojo Satoru, JJK)
 * Paralyses and deals damage to all entities in a radius.
 * Prerequisite: 20 quests + one universal ability at Level 3.
 */
public class InfiniteVoidAbility extends UniversalAbility {

    public static final String ID = "infinite_void";

    // Track active domain by player UUID
    public static final java.util.Set<UUID> ACTIVE_DOMAINS = new java.util.HashSet<>();

    private static final double[]RADIUS   = {0, 15, 20, 25, 30};
    private static final float[] DPS      = {0, 1f, 1.5f, 2f, 2.5f}; // hearts/s
    private static final int[]   DURATION = {0, 100, 140, 180, 240}; // ticks
    private static final float[] MANA     = {0, 70f, 65f, 60f, 55f};
    private static final int[]   COOLDOWN = {0, 1800, 1600, 1400, 1200};
    private static final int[]   MP_COST  = {0, 250, 150, 300, 500};

    public InfiniteVoidAbility() {
        super(ID, "Domain Expansion: Infinite Void", "Paralyses all enemies in range and deals continuous damage.", 250, 4);
    }

    @Override
    public boolean activate(ServerPlayer player, QuirkComponent component, int upgradeLevel, int held) {
        if (held < 40) { // must hold 2 seconds
            player.sendSystemMessage(Component.literal("§eHold for 2 seconds to open the Domain!"));
            return false;
        }

        if (component.isOnCooldown("ua_" + ID)) return false;
        ManaComponent mana = ManaComponent.get(player);
        if (mana == null || !mana.consume(MANA[upgradeLevel])) {
            player.sendSystemMessage(Component.literal("§bNot enough Mana!"));
            return false;
        }

        // Domain-vs-domain: if another domain is active from the same player, cancel it
        ACTIVE_DOMAINS.add(player.getUUID());

        // Announce to nearby players
        ServerLevel world = (net.minecraft.server.level.ServerLevel) player.level();
        ((net.minecraft.server.level.ServerLevel) world).getPlayers(p -> true).stream()
            .filter(p -> p.distanceToSqr(player) <= 2500) // 50 blocks
            .forEach(p -> p.sendSystemMessage(Component.literal("§d" + player.getName().getString() + " §fis opening a Domain: §dInfinite Void§f!")));

        // Store domain state
        component.setActiveData("iv_ticks", DURATION[upgradeLevel]);
        component.setActiveData("iv_dps", DPS[upgradeLevel]);
        component.setActiveData("iv_radius", RADIUS[upgradeLevel]);
        component.setActiveData("iv_level", upgradeLevel);

        // Visual kickoff
        ParticleUtil.voidCurtain(world, player.position(), RADIUS[upgradeLevel], 80);
        SuperwarsNetwork.sendDomainExpansionEffect(player, "infinite_void", (float)RADIUS[upgradeLevel]);

        // BossEvent countdown
        net.samplecraft.superwars.scoreboard.DomainBossBar.create(
            player, "Domain Expansion: Infinite Void",
            DURATION[upgradeLevel], true
        );

        component.setCooldown("ua_" + ID, (int)(COOLDOWN[upgradeLevel] * SuperwarsConfig.get().cooldownMultiplier));
        return true;
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component, int upgradeLevel) {
        Object ticksObj = component.getActiveData("iv_ticks");
        if (!(ticksObj instanceof Integer ticks) || ticks <= 0) {
            ACTIVE_DOMAINS.remove(player.getUUID());
            return;
        }
        component.setActiveData("iv_ticks", ticks - 1);

        ServerLevel world = (net.minecraft.server.level.ServerLevel) player.level();
        double radius = (double) component.getActiveData("iv_radius");
        float dps = (float) component.getActiveData("iv_dps");

        // Deal DPS every 20 ticks (1/s)
        if (ticks % 20 == 0) {
            List<LivingEntity> targets = CombatUtil.getEntitiesInRadius(world, player.position(), radius, player);
            boolean affectsPlayers = SuperwarsConfig.get().infiniteVoidAffectsPlayers;
            for (LivingEntity e : targets) {
                if (!affectsPlayers && e instanceof ServerPlayer) continue;
                CombatUtil.dealDamage(e, player, dps);
                CombatUtil.root(e, 1); // root 1s (refreshed each second)
                // White screen wash effect for players
                if (e instanceof ServerPlayer sp)
                    SuperwarsNetwork.sendScreenEffect(sp, "void_white", 0.3f);
            }
        }

        // Ongoing particle effect
        if (player.tickCount % 5 == 0)
            ParticleUtil.voidCurtain(world, player.position(), radius, 15);

        // Level 4 bonus: residual void zone on death
        if (ticks == 1 && upgradeLevel >= 4) {
            component.setActiveData("iv_residual_ticks", 60);
            component.setActiveData("iv_residual_radius", radius * 0.5);
        }

        // Handle residual
        Object resid = component.getActiveData("iv_residual_ticks");
        if (resid instanceof Integer r && r > 0) {
            component.setActiveData("iv_residual_ticks", r - 1);
            double rr = (double) component.getActiveData("iv_residual_radius");
            if (player.tickCount % 4 == 0) ParticleUtil.ring(world, player.position(), rr, 10, ParticleTypes.END_ROD, 0.1);
            // Slow entities in residual zone
            CombatUtil.getEntitiesInRadius(world, player.position(), rr, player).forEach(e -> CombatUtil.applyEffect(e, MobEffects.SLOWNESS, 2, 1));
        }
    }

    @Override public int getMpUpgradeCost(int l) { return l<MP_COST.length?MP_COST[l]:500; }
    @Override public float getManaCost(int l)     { return MANA[Math.min(l,4)]; }
    @Override public int getCooldownTicks(int l)  { return COOLDOWN[Math.min(l,4)]; }
    @Override public float getDamage(int l)        { return DPS[Math.min(l,4)]; }
}
