package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.LightLayer;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;

import java.util.List;

/** Quirk: Dark Shadow (Fumikage Tokoyami) */
public class DarkShadowQuirk extends Quirk {

    private static final float[] DAMAGE = {0,7,7.7f,8.4f,9.1f,10.5f,11.4f,12.3f,13.3f,14.4f,15.6f};
    private static final float[] MANA   = {0,25,24,23,22,20,18,16,14,12,10};
    private static final int[]   CD     = {0,140,135,130,125,120,115,110,105,100,95};

    public DarkShadowQuirk() {
        super("dark_shadow", "Dark Shadow", QuirkTier.EMITTER);
        for (int i = 1; i <= 10; i++) {
            damageByLevel[i] = DAMAGE[i]; manaCostByLevel[i] = MANA[i]; cooldownByLevel[i] = CD[i];
        }

        addSubAbility(new SubAbility("dark_shadow_shield", "Dark Shadow Shield",
                "Dark Shadow blocks the next incoming attack entirely.", 4, 0) {
            { manaCost[1]=20; manaCost[2]=18; manaCost[3]=15; cooldown[1]=400; cooldown[2]=360; cooldown[3]=300; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                c.setActiveData("dark_shield_active", true);
                ParticleUtil.playerAura((ServerLevel)p.level(), p, ParticleTypes.SQUID_INK, 20);
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("shadow_grab", "Shadow Grab",
                "Dark Shadow seizes one target: immobilised 3s, 3 hearts/s.", 6, 1) {
            { damage[1]=3; damage[2]=4; damage[3]=5;
              manaCost[1]=25; manaCost[2]=22; manaCost[3]=20;
              cooldown[1]=300; cooldown[2]=260; cooldown[3]=220; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                LivingEntity t = CombatUtil.getLookedAtEntity(p, 7);
                if (t != null) {
                    int dur = CombatUtil.scaleCC(3, t instanceof ServerPlayer);
                    CombatUtil.root(t, dur);
                    c.setActiveData("shadow_grab_target", t.getUUID());
                    c.setActiveData("shadow_grab_ticks", dur * 20);
                    c.setActiveData("shadow_grab_dps", getScaledDamage(lvl));
                    ParticleUtil.sphere((ServerLevel)p.level(), t.position().add(0,1,0), 1, 20, ParticleTypes.SQUID_INK);
                }
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("black_ankh", "Black Ankh",
                "Dark Shadow projectile passes through enemies: 8 hearts each.", 8, 2) {
            { damage[1]=8; damage[2]=10; damage[3]=12;
              manaCost[1]=30; manaCost[2]=27; manaCost[3]=24;
              cooldown[1]=260; cooldown[2]=230; cooldown[3]=200; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                ServerLevel w = (ServerLevel)p.level();
                Vec3 look = p.getLookAngle();
                // Penetrating beam in look direction
                List<LivingEntity> hits = CombatUtil.getEntitiesInCone(w, p.getEyePosition(), look, 15, 5, p);
                for (LivingEntity e : hits) CombatUtil.dealDamage(e, p, getScaledDamage(lvl));
                ParticleUtil.beam(w, p.getEyePosition(), p.getEyePosition().add(look.scale(15)), 0.3, ParticleTypes.SQUID_INK);
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("ragnarok", "Ragnarök",
                "ULTIMATE (dark only): Berserk Dark Shadow 8s — 15 hearts/s auto-attack.", 10, 3) {
            { damage[1]=15; damage[2]=18; damage[3]=22;
              manaCost[1]=60; manaCost[2]=55; manaCost[3]=50;
              cooldown[1]=1200; cooldown[2]=1100; cooldown[3]=1000; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                ServerLevel w = (ServerLevel)p.level();
                if (w.getBrightness(LightLayer.BLOCK, p.blockPosition()) > 7) {
                    p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cRagnarök requires darkness!"));
                    return false;
                }
                c.setActiveData("ragnarok_ticks", 160);
                c.setActiveData("ragnarok_damage", getScaledDamage(lvl));
                setCooldown(c, lvl);
                return true;
            }
        });
    }

    @Override
    public boolean activate(ServerPlayer player, QuirkComponent component, int held) {
        if (!checkCooldown(player, component)) return false;
        int level = component.getQuirkLevel();
        if (!checkAndConsumeMana(player, level)) return false;

        ServerLevel world = (ServerLevel)player.level();
        boolean isDark = world.getBrightness(LightLayer.BLOCK, player.blockPosition()) <= 7;

        float dmg = getScaledDamage(level) * (isDark ? 1.43f : 1f); // ~10 hearts in dark vs 7 normally
        double reach = 5 + level * 0.2;

        List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(world, player.position(), reach, player);
        for (LivingEntity e : hits) {
            CombatUtil.dealDamage(e, player, dmg);
            CombatUtil.knockback(e, player.position(), 1.5);
        }

        // Black tendrils
        ParticleUtil.sphere(world, player.position().add(0,1.5,0), reach, isDark ? 60 : 40, ParticleTypes.SQUID_INK);
        ParticleUtil.playerAura(world, player, ParticleTypes.SQUID_INK, 15);
        // Yellow eyes effect
        world.sendParticles(ParticleUtil.dust(1f,1f,0.1f,1.5f),
            player.getX(), player.getY()+1.8, player.getZ(), 5, 0.2, 0.1, 0.2, 0);

        setCooldown(component, level);
        return true;
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component) {
        ServerLevel w = (ServerLevel)player.level();

        // Orbit dark particles
        if (player.tickCount % 8 == 0) {
            ParticleUtil.playerAura(w, player, ParticleTypes.SQUID_INK, 3);
        }

        // Shadow grab tick (DPS)
        Object grabTicks = component.getActiveData("shadow_grab_ticks");
        if (grabTicks instanceof Integer t && t > 0) {
            component.setActiveData("shadow_grab_ticks", t - 1);
            if (t % 20 == 0) { // once per second
                Object uid = component.getActiveData("shadow_grab_target");
                if (uid instanceof java.util.UUID id) {
                    net.minecraft.world.entity.Entity e = w.getEntity(id);
                    if (e instanceof LivingEntity le) {
                        float dps = (float)(double)component.getActiveData("shadow_grab_dps");
                        CombatUtil.dealDamage(le, player, dps);
                    }
                }
            }
        }

        // Ragnarök tick
        Object ragTicks = component.getActiveData("ragnarok_ticks");
        if (ragTicks instanceof Integer t && t > 0) {
            component.setActiveData("ragnarok_ticks", t - 1);
            if (t % 20 == 0) { // once per second
                float dmg = (float)(double)component.getActiveData("ragnarok_damage");
                List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(w, player.position(), 6, player);
                for (LivingEntity e : hits) CombatUtil.dealDamage(e, player, dmg);
            }
            if (player.tickCount % 3 == 0)
                ParticleUtil.sphere(w, player.position().add(0,1.5,0), 5, 20, ParticleTypes.SQUID_INK);
        }
    }

    @Override
    public void applyPassive(ServerPlayer player, QuirkComponent component) {
        // Dark bonus handled in tickActive / activate
    }
}
