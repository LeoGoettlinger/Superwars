package net.samplecraft.superwars.quirk.impl;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;

import java.util.List;

/** Quirk: Explosion (Katsuki Bakugo) */
public class ExplosionQuirk extends Quirk {

    private static final float[] DAMAGE = {0,7,7.7f,8.4f,9.1f,10.5f,11.4f,12.3f,13.3f,14.4f,15.6f};
    private static final float[] MANA   = {0,30,29,28,27,25,23,21,19,17,15};
    private static final int[]   CD     = {0,160,155,150,145,140,130,120,110,105,100};

    public ExplosionQuirk() {
        super("explosion", "Explosion", QuirkTier.EMITTER);
        for (int i = 1; i <= 10; i++) {
            damageByLevel[i] = DAMAGE[i]; manaCostByLevel[i] = MANA[i]; cooldownByLevel[i] = CD[i];
        }

        // Sub 1: AP Shot (Lv4)
        addSubAbility(new SubAbility("ap_shot", "AP Shot",
                "Concentrated single blast, 11 hearts, 30% armour pierce.", 4, 0) {
            { damage[1]=11; damage[2]=13; damage[3]=15;
              manaCost[1]=22; manaCost[2]=20; manaCost[3]=18;
              cooldown[1]=200; cooldown[2]=180; cooldown[3]=160; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent comp, int lvl) {
                if (isOnCooldown(comp) || !consumeMana(player, lvl)) return false;
                LivingEntity target = CombatUtil.getLookedAtEntity(player, 15);
                if (target != null) {
                    CombatUtil.dealDamage(target, player, getScaledDamage(lvl));
                    // Knock back slightly
                    CombatUtil.knockback(target, player.position(), 1.0);
                }
                ServerLevel w = (ServerLevel)player.level();
                Vec3 look = player.getEyePosition().add(player.getLookAngle().scale(5));
                ParticleUtil.burst(w, look, 30, ParticleTypes.EXPLOSION, 0.3);
                setCooldown(comp, lvl);
                return true;
            }
        });

        // Sub 2: Stun Explosion (Lv6)
        addSubAbility(new SubAbility("stun_explosion", "Stun Explosion",
                "Wide-area 5-block blast, 5 hearts + 1.5s stun to all.", 6, 1) {
            { damage[1]=5; damage[2]=6; damage[3]=7;
              manaCost[1]=28; manaCost[2]=25; manaCost[3]=22;
              cooldown[1]=300; cooldown[2]=270; cooldown[3]=240; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent comp, int lvl) {
                if (isOnCooldown(comp) || !consumeMana(player, lvl)) return false;
                ServerLevel w = (ServerLevel)player.level();
                Vec3 pos = player.position();
                List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(w, pos, 5, player);
                for (LivingEntity e : hits) {
                    CombatUtil.dealDamage(e, player, getScaledDamage(lvl));
                    CombatUtil.root(e, CombatUtil.scaleCC(2, e instanceof ServerPlayer));
                }
                ParticleUtil.sphere(w, pos, 5, 60, ParticleTypes.EXPLOSION);
                for (int r = 1; r <= 3; r++)
                    ParticleUtil.ring(w, pos, r * 1.5, 20, ParticleUtil.dust(1f,0.5f,0f,1.5f), 0.1);
                setCooldown(comp, lvl);
                return true;
            }
        });

        // Sub 3: Howitzer Impact (Lv8)
        addSubAbility(new SubAbility("howitzer_impact", "Howitzer Impact",
                "Rotating fire ball: 14 hearts, 4-block radius.", 8, 2) {
            { damage[1]=14; damage[2]=16; damage[3]=18;
              manaCost[1]=35; manaCost[2]=32; manaCost[3]=28;
              cooldown[1]=400; cooldown[2]=360; cooldown[3]=320; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent comp, int lvl) {
                if (isOnCooldown(comp) || !consumeMana(player, lvl)) return false;
                ServerLevel w = (ServerLevel)player.level();
                Vec3 look = player.getLookAngle();
                Vec3 target = player.getEyePosition().add(look.scale(8));
                List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(w, target, 4, player);
                for (LivingEntity e : hits) {
                    CombatUtil.dealDamage(e, player, getScaledDamage(lvl));
                    CombatUtil.knockback(e, target, 2.5);
                }
                ParticleUtil.sphere(w, target, 4, 70, ParticleTypes.FLAME);
                ParticleUtil.sphere(w, target, 4, 40, ParticleTypes.EXPLOSION);
                ParticleUtil.risingSpiral(w, target, 2, 30, ParticleUtil.dust(1f,0.3f,0f,1.5f), 3);
                setCooldown(comp, lvl);
                return true;
            }
        });

        // Sub 4: Cluster Grenade (Lv10)
        addSubAbility(new SubAbility("cluster_grenade", "Cluster Grenade",
                "Fan of 6 explosions, 5 hearts each.", 10, 3) {
            { damage[1]=5; damage[2]=6; damage[3]=7;
              manaCost[1]=40; manaCost[2]=36; manaCost[3]=32;
              cooldown[1]=500; cooldown[2]=450; cooldown[3]=400; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent comp, int lvl) {
                if (isOnCooldown(comp) || !consumeMana(player, lvl)) return false;
                ServerLevel w = (ServerLevel)player.level();
                Vec3 origin = player.getEyePosition();
                Vec3 look = player.getLookAngle();
                // Fan 6 directions ±30°, ±60°, ±90° horizontally
                double[] angles = {-60, -30, 0, 0, 30, 60};
                for (double angle : angles) {
                    double rad = Math.toRadians(angle);
                    Vec3 dir = rotateHorizontal(look, rad);
                    Vec3 target = origin.add(dir.scale(10));
                    List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(w, target, 2, player);
                    for (LivingEntity e : hits)
                        CombatUtil.dealDamage(e, player, getScaledDamage(lvl));
                    ParticleUtil.burst(w, target, 20, ParticleTypes.EXPLOSION, 0.3);
                    ParticleUtil.burst(w, target, 15, ParticleTypes.FLAME, 0.2);
                }
                setCooldown(comp, lvl);
                return true;
            }

            private Vec3 rotateHorizontal(Vec3 v, double angle) {
                double cos = Math.cos(angle), sin = Math.sin(angle);
                return new Vec3(v.x*cos - v.z*sin, v.y, v.x*sin + v.z*cos);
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

        // Fire two blasts — second is offset slightly
        for (int i = 0; i < 2; i++) {
            double offset = (i == 0) ? -0.2 : 0.2;
            Vec3 blastCenter = origin.add(look.scale(6)).add(
                new Vec3(-look.z * offset, 0, look.x * offset));

            List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(world, blastCenter, 2.5, player);
            for (LivingEntity e : hits) {
                CombatUtil.dealDamage(e, player, getScaledDamage(level));
                CombatUtil.knockback(e, blastCenter, 1.8);
            }

            // Orange explosion + black smoke
            ParticleUtil.sphere(world, blastCenter, 2, 25, ParticleTypes.EXPLOSION);
            ParticleUtil.sphere(world, blastCenter, 2, 15, ParticleTypes.LARGE_SMOKE);
            ParticleUtil.burst(world, blastCenter, 10, ParticleUtil.dust(1f, 0.5f, 0f, 1.5f), 0.4);
        }
        // Flash hands
        ParticleUtil.playerAura(world, player, ParticleUtil.dust(1f, 0.7f, 0f, 1.2f), 10);

        setCooldown(component, level);
        return true;
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component) {
        // Idle: occasional palm pops
        if (player.tickCount % 25 == 0) {
            ParticleUtil.playerAura((ServerLevel)player.level(), player,
                ParticleUtil.dust(1f, 0.5f, 0f, 0.8f), 2);
        }
    }
}
