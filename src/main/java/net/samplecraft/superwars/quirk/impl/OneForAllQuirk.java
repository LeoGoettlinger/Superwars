package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;

import java.util.List;

/**
 * Quirk: One For All (Izuku Midoriya)
 *
 * Primary: Charged fist smash — green-white energy shockwave cone.
 *   Tap = quick punch (normal), Hold 1s = Full Cowling boost punch (red-green).
 * Passive: Green electric sparks idle. +10% knockback resistance.
 * Toggle sub-ability: Full Cowling — boosts speed/jump.
 */
public class OneForAllQuirk extends Quirk {

    // per-level damage (hearts)
    private static final float[] DAMAGE = {0, 8, 8.8f, 9.6f, 10.4f, 11.9f, 12.9f, 13.9f, 15.1f, 16.4f, 18f};
    // per-level mana cost
    private static final float[] MANA   = {0, 35, 34, 33, 32, 30, 28, 26, 24, 22, 20};
    // per-level cooldown in ticks
    private static final int[]   CD     = {0, 200, 195, 190, 185, 175, 165, 150, 140, 130, 120}; // 10s base

    public OneForAllQuirk() {
        super("one_for_all", "One For All", QuirkTier.ACCUMULATION);

        for (int i = 1; i <= 10; i++) {
            damageByLevel[i]   = DAMAGE[i];
            manaCostByLevel[i] = MANA[i];
            cooldownByLevel[i] = CD[i];
        }

        // Sub-ability 1: Full Cowling (Lv4)
        addSubAbility(new SubAbility("full_cowling", "Full Cowling",
                "Toggle: +40% speed, +1.5 block jump height. Costs 8 Mana/s.", 4, 0) {
            { manaCost[1]=0; manaCost[2]=0; manaCost[3]=0; cooldown[1]=60; cooldown[2]=60; cooldown[3]=60; }

            @Override
            public String getToggleKey() { return "full_cowling"; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent component, int upgradeLevel) {
                boolean active = component.isToggleActive("full_cowling");
                component.setToggle("full_cowling", !active);
                if (!active) {
                    player.sendSystemMessage(Component.literal("§aFull Cowling activated!"));
                    // Speed and jump boost applied in tickActive
                } else {
                    player.sendSystemMessage(Component.literal("§7Full Cowling deactivated."));
                    player.removeEffect(MobEffects.SPEED);
                    player.removeEffect(MobEffects.JUMP_BOOST);
                }
                return true;
            }

            @Override
            public void tickActive(ServerPlayer player, QuirkComponent component, int upgradeLevel) {
                if (!component.isToggleActive("full_cowling")) return;
                // Drain mana
                var mana = net.samplecraft.superwars.component.ManaComponent.get(player);
                if (mana == null || !mana.consumeRaw(8f / 20f)) { // 8 mana/s → /20 per tick
                    component.setToggle("full_cowling", false);
                    player.removeEffect(MobEffects.SPEED);
                    player.removeEffect(MobEffects.JUMP_BOOST);
                    return;
                }
                // Apply effects every tick (refreshes 1-tick duration = permanent while toggled)
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    MobEffects.SPEED, 5, 2, false, false));
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    MobEffects.JUMP_BOOST, 5, 2, false, false));
                // Particle: green sparks around player
                if (player.tickCount % 3 == 0) {
                    ParticleUtil.playerAura((ServerLevel)player.level(), player,
                        ParticleUtil.dust(0.3f, 1f, 0.3f, 1.2f), 4);
                }
            }
        });

        // Sub-ability 2: Delaware Smash (Lv6)
        addSubAbility(new SubAbility("delaware_smash", "Delaware Smash",
                "Shockwave flick: 6 hearts + 2s Slowness.", 6, 1) {
            { damage[1]=6; damage[2]=8; damage[3]=10;
              manaCost[1]=20; manaCost[2]=18; manaCost[3]=16;
              cooldown[1]=200; cooldown[2]=180; cooldown[3]=160; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent component, int upgradeLevel) {
                if (isOnCooldown(component)) return false;
                if (!consumeMana(player, upgradeLevel)) return false;
                ServerLevel world = (ServerLevel)player.level();
                Vec3 look = player.getLookAngle();
                Vec3 origin = player.getEyePosition();
                List<LivingEntity> hits = CombatUtil.getEntitiesInCone(world, origin, look, 10, 20, player);
                for (LivingEntity e : hits) {
                    CombatUtil.dealDamage(e, player, getScaledDamage(upgradeLevel));
                    CombatUtil.applyEffect(e, MobEffects.SLOWNESS, CombatUtil.scaleCC(2, e instanceof ServerPlayer), 2);
                    CombatUtil.knockback(e, origin, 1.5);
                }
                ParticleUtil.cone(world, origin, look, 10, 25, 40, ParticleTypes.CRIT);
                setCooldown(component, upgradeLevel);
                return true;
            }
        });

        // Sub-ability 3: Manchester Smash (Lv8)
        addSubAbility(new SubAbility("manchester_smash", "Manchester Smash",
                "Overhead axe-kick: 10 hearts, launches targets 3 blocks up.", 8, 2) {
            { damage[1]=10; damage[2]=12; damage[3]=14;
              manaCost[1]=25; manaCost[2]=22; manaCost[3]=20;
              cooldown[1]=300; cooldown[2]=280; cooldown[3]=260; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent component, int upgradeLevel) {
                if (isOnCooldown(component)) return false;
                if (!consumeMana(player, upgradeLevel)) return false;
                ServerLevel world = (ServerLevel)player.level();
                Vec3 pos = player.position();
                List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(world, pos, 3, player);
                for (LivingEntity e : hits) {
                    CombatUtil.dealDamage(e, player, getScaledDamage(upgradeLevel));
                    CombatUtil.launchUp(e, 0.8);
                }
                ParticleUtil.sphere(world, pos, 3, 50, ParticleUtil.dust(0.2f, 1f, 0.2f, 1.5f));
                ParticleUtil.shockwave(world, pos, 3, 3, ParticleTypes.CRIT);
                setCooldown(component, upgradeLevel);
                return true;
            }
        });

        // Sub-ability 4: 100% Detroit Smash (Lv10)
        addSubAbility(new SubAbility("detroit_smash_100", "100% Detroit Smash",
                "ULTIMATE: Omnidirectional shockwave — 14 hearts in 12 blocks. Self: Weakness II for 8s.", 10, 3) {
            { damage[1]=14; damage[2]=17; damage[3]=20;
              manaCost[1]=55; manaCost[2]=50; manaCost[3]=45;
              cooldown[1]=1200; cooldown[2]=1100; cooldown[3]=1000; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent component, int upgradeLevel) {
                if (isOnCooldown(component)) return false;
                if (!consumeMana(player, upgradeLevel)) return false;
                ServerLevel world = (ServerLevel)player.level();
                Vec3 pos = player.position();
                // Sacrifice 10 HP (5 hearts) temporarily — via direct health reduction
                player.setHealth(Math.max(1f, player.getHealth() - 10f));
                List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(world, pos, 12, player);
                for (LivingEntity e : hits) {
                    CombatUtil.dealDamage(e, player, getScaledDamage(upgradeLevel));
                    CombatUtil.knockback(e, pos, 3.0);
                }
                CombatUtil.applyEffect(player, MobEffects.WEAKNESS, 8, 1);
                // Big visual
                for (int r = 1; r <= 6; r++) {
                    ParticleUtil.ring(world, pos, r * 2, 30, ParticleTypes.CLOUD, 0.1);
                    ParticleUtil.ring(world, pos, r * 2, 20, ParticleUtil.dust(1f,0.3f,0.1f,1.5f), 0.5);
                }
                setCooldown(component, upgradeLevel);
                return true;
            }
        });
    }

    @Override
    public boolean activate(ServerPlayer player, QuirkComponent component, int held) {
        if (!checkCooldown(player, component)) return false;
        int level = component.getQuirkLevel();
        if (!checkAndConsumeMana(player, level)) return false;

        ServerLevel world = (net.minecraft.server.level.ServerLevel) player.level();
        Vec3 origin = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        boolean charged = held >= 20; // held 1+ second

        float dmg = getScaledDamage(level);
        double coneRange = 4 + (level * 0.2);
        double coneAngle = 20 + level;

        List<LivingEntity> hits = CombatUtil.getEntitiesInCone(world, origin, look, coneRange, coneAngle, player);
        for (LivingEntity e : hits) {
            CombatUtil.dealDamage(e, player, charged ? dmg * 1.5f : dmg);
            CombatUtil.knockback(e, origin, charged ? 2.5 : 1.5);
        }

        // Particles: green lightning if not charged, red-green if charged
        if (charged) {
            ParticleUtil.cone(world, origin, look, coneRange, coneAngle, 60,
                ParticleUtil.dust(1f, 0.2f, 0.1f, 1.5f));
            ParticleUtil.cone(world, origin, look, coneRange, coneAngle, 40,
                ParticleUtil.dust(0.2f, 1f, 0.3f, 1.2f));
            ParticleUtil.playerAura(world, player, ParticleTypes.CLOUD, 20);
        } else {
            ParticleUtil.cone(world, origin, look, coneRange, coneAngle, 40,
                ParticleUtil.dust(0.3f, 1f, 0.3f, 1.2f));
            ParticleUtil.shockwave(world, player.position(), coneRange, 2, ParticleTypes.CRIT);
        }

        setCooldown(component, level);
        return true;
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component) {
        // Tick full cowling sub-ability if active
        if (component.isToggleActive("full_cowling") && component.isSubAbilityUnlocked("full_cowling")) {
            SubAbility sa = getSubAbilities().get(0);
            sa.tickActive(player, component, component.getSubAbilityLevel("full_cowling"));
        }

        // Passive green sparks every 10 ticks
        if (player.tickCount % 10 == 0) {
            ParticleUtil.playerAura((ServerLevel)player.level(), player,
                ParticleUtil.dust(0.3f, 1f, 0.3f, 0.8f), 3);
        }
    }

    @Override
    public void applyPassive(ServerPlayer player, QuirkComponent component) {
        // +10% knockback resistance via attribute (applied as a modifier)
        // Knockback resistance in Minecraft is 0.0 to 1.0
        // We'll add 0.1 as a modifier
        var attr = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (attr != null) {
            attr.removeModifier(PASSIVE_MODIFIER_ID);
            attr.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                PASSIVE_MODIFIER_ID,
                0.1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        }
    }

    @Override
    public void removePassive(ServerPlayer player, QuirkComponent component) {
        var attr = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (attr != null) attr.removeModifier(PASSIVE_MODIFIER_ID);
        player.removeEffect(MobEffects.SPEED);
        player.removeEffect(MobEffects.JUMP_BOOST);
        component.setToggle("full_cowling", false);
    }

    private static final net.minecraft.resources.Identifier PASSIVE_MODIFIER_ID =
        net.minecraft.resources.Identifier.fromNamespaceAndPath("superwars", "ofa_knockback");
}
