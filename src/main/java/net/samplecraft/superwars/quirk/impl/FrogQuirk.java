package net.samplecraft.superwars.quirk.impl;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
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

/** Quirk: Frog (Tsuyu Asui) */
public class FrogQuirk extends Quirk {

    private static final float[] DAMAGE = {0,4,4.4f,4.8f,5.2f,6f,6.5f,7f,7.5f,8f,9f};
    private static final float[] MANA   = {0,15,14,13,12,11,10,9,8,7,6};
    private static final int[]   CD     = {0,120,115,110,105,100,95,90,85,80,75};

    public FrogQuirk() {
        super("frog", "Frog", QuirkTier.MUTATION);
        for (int i = 1; i <= 10; i++) {
            damageByLevel[i] = DAMAGE[i]; manaCostByLevel[i] = MANA[i]; cooldownByLevel[i] = CD[i];
        }

        addSubAbility(new SubAbility("tongue_whip", "Tongue Whip",
                "Horizontal tongue sweep: 5 hearts in a 4-block arc.", 4, 0) {
            { damage[1]=5; damage[2]=6.5f; damage[3]=8;
              manaCost[1]=18; manaCost[2]=16; manaCost[3]=14;
              cooldown[1]=180; cooldown[2]=160; cooldown[3]=140; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                ServerLevel w = (ServerLevel)p.level();
                Vec3 look = p.getLookAngle(); look = new Vec3(look.x, 0, look.z).normalize();
                List<LivingEntity> hits = CombatUtil.getEntitiesInCone(w, p.position(), look, 4, 90, p);
                for (LivingEntity e : hits) { CombatUtil.dealDamage(e, p, getScaledDamage(lvl)); CombatUtil.knockback(e, p.position(), 1.2); }
                ParticleUtil.cone(w, p.position(), look, 4, 90, 35, ParticleUtil.dust(0.4f,0.8f,0.3f,1.2f));
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("mucus_camouflage", "Mucus Camouflage",
                "Toggle invisibility for 8s. Cannot use other abilities while active.", 6, 1) {
            { manaCost[1]=20; manaCost[2]=18; manaCost[3]=15;
              cooldown[1]=300; cooldown[2]=260; cooldown[3]=220; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                int dur = 160 + (lvl-1)*20;
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, dur, 0, false, true));
                c.setActiveData("camo_ticks", dur);
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("tongue_grapple", "Tongue Grapple",
                "Latch onto a block and pull self toward it (grapple, 20 blocks).", 8, 2) {
            { manaCost[1]=12; manaCost[2]=10; manaCost[3]=8;
              cooldown[1]=120; cooldown[2]=100; cooldown[3]=80; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                // Raycast to a block and launch player toward it
                Vec3 eye = p.getEyePosition();
                Vec3 look = p.getLookAngle();
                Vec3 target = eye.add(look.scale(20));
                Vec3 dir = target.subtract(p.position()).normalize().scale(1.5);
                p.setDeltaMovement(dir); p.syncVelocity = true;
                ParticleUtil.beam((ServerLevel)p.level(), eye, target, 0.5, ParticleUtil.dust(0.4f,0.8f,0.3f,1f));
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("venom_spit", "Venom Spit",
                "Toxic mucus glob: 3 hearts + Poison II for 5s.", 10, 3) {
            { damage[1]=3; damage[2]=4; damage[3]=5;
              manaCost[1]=18; manaCost[2]=16; manaCost[3]=14;
              cooldown[1]=200; cooldown[2]=170; cooldown[3]=140; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                LivingEntity t = CombatUtil.getLookedAtEntity(p, 15);
                if (t != null) {
                    CombatUtil.dealDamage(t, p, getScaledDamage(lvl));
                    CombatUtil.poison(t, 5, 1);
                    ParticleUtil.sphere((ServerLevel)p.level(), t.position().add(0,1,0), 0.8, 15, ParticleUtil.dust(0.5f,0.8f,0.2f,1f));
                }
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
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double range = 12 + level * 0.8;

        LivingEntity target = CombatUtil.getLookedAtEntity(player, range);
        if (target != null) {
            CombatUtil.dealDamage(target, player, getScaledDamage(level));
            // Pull target toward player
            Vec3 dir = player.position().subtract(target.position()).normalize().scale(0.8);
            target.setDeltaMovement(dir.x, dir.y + 0.2, dir.z); target.syncVelocity = true;
            if (level >= 10) CombatUtil.applyEffect(target, MobEffects.SLOWNESS, 1, 3);
            // Tongue beam visual
            ParticleUtil.beam(world, eye, target.position().add(0,1,0), 0.3, ParticleUtil.dust(0.4f,0.8f,0.3f,1.2f));
            // Sound via particle proxy
            world.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY()+1, target.getZ(), 3, 0, 0, 0, 0.1);
        }
        setCooldown(component, level);
        return true;
    }

    @Override
    public void applyPassive(ServerPlayer player, QuirkComponent component) {
        // Fall damage reduction and wall-cling handled in mixin
        player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, Integer.MAX_VALUE, 0, false, false));
    }

    @Override
    public void removePassive(ServerPlayer player, QuirkComponent component) {
        player.removeEffect(MobEffects.DOLPHINS_GRACE);
    }
}
