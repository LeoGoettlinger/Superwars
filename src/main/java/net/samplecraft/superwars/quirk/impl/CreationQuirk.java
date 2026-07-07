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

/** Quirk: Creation (Momo Yaoyorozu) — cycles between Shield/Cannon/Net modes */
public class CreationQuirk extends Quirk {

    private static final float[] MANA = {0,30,29,28,27,25,23,21,19,17,15};
    private static final int[]   CD   = {0,300,285,270,255,240,225,210,195,180,165};

    public CreationQuirk() {
        super("creation", "Creation", QuirkTier.EMITTER);
        for (int i = 1; i <= 10; i++) { manaCostByLevel[i] = MANA[i]; cooldownByLevel[i] = CD[i]; }

        addSubAbility(new SubAbility("insulator_suit", "Insulator Suit",
                "Grants resistance to fire, lightning, freeze for 10s.", 4, 0) {
            { manaCost[1]=22; manaCost[2]=20; manaCost[3]=18; cooldown[1]=400; cooldown[2]=360; cooldown[3]=320; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                int dur = (200 + (lvl-1)*40);
                p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, dur, 0, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, dur, 0, false, true));
                ParticleUtil.playerAura((ServerLevel)p.level(), p, ParticleUtil.dust(0.4f,0.4f,1f,1.2f), 20);
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("wrecking_ball", "Wrecking Ball",
                "Ball-and-chain swing: 10 hearts in a 3-block arc.", 6, 1) {
            { damage[1]=10; damage[2]=12; damage[3]=14;
              manaCost[1]=28; manaCost[2]=25; manaCost[3]=22;
              cooldown[1]=280; cooldown[2]=250; cooldown[3]=220; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                ServerLevel w = (ServerLevel)p.level();
                Vec3 look = p.getLookAngle(); look = new Vec3(look.x, 0, look.z).normalize();
                List<LivingEntity> hits = CombatUtil.getEntitiesInCone(w, p.position(), look, 3, 60, p);
                for (LivingEntity e : hits) { CombatUtil.dealDamage(e, p, getScaledDamage(lvl)); CombatUtil.knockback(e, p.position(), 2.0); }
                ParticleUtil.cone(w, p.position(), look, 3, 60, 40, ParticleUtil.dust(0.5f,0.3f,0.8f,1.5f));
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("staff_weapon", "Staff Weapon",
                "Creates staff: +4 hearts melee + extended reach for 10s.", 8, 2) {
            { manaCost[1]=25; manaCost[2]=22; manaCost[3]=20; cooldown[1]=400; cooldown[2]=360; cooldown[3]=320; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                int dur = 200 + (lvl-1)*20;
                p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, dur, 1, false, true));
                ParticleUtil.playerAura((ServerLevel)p.level(), p, ParticleUtil.dust(0.5f,0.3f,0.8f,1.2f), 15);
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("ultimate_cannon", "Ultimate Cannon",
                "Deploys auto-turret for 15s: 6 hearts/shot every 2s.", 10, 3) {
            { manaCost[1]=45; manaCost[2]=40; manaCost[3]=35; cooldown[1]=600; cooldown[2]=540; cooldown[3]=480; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                // Spawn a CannonEntity (auto-attacking mob)
                Vec3 pos = p.position().add(p.getLookAngle().scale(2));
                net.samplecraft.superwars.entity.CannonEntity cannon =
                    new net.samplecraft.superwars.entity.CannonEntity(
                        net.samplecraft.superwars.registry.SuperwarsEntities.CANNON,
                        (ServerLevel)p.level(), p, 6 + (lvl-1)*2f, 300 + (lvl-1)*50);
                cannon.setPos(pos.x, pos.y, pos.z);
                ((ServerLevel)p.level()).addFreshEntity(cannon);
                ParticleUtil.burst((ServerLevel)p.level(), pos, 30, ParticleUtil.dust(0.5f,0.3f,0.8f,1.5f), 0.3);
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
        // Cycle mode: shield → cannon → net → (shield again)
        String mode = (String)component.getActiveData("creation_mode");
        if (mode == null) mode = "shield";

        switch (mode) {
            case "shield" -> {
                // Grant absorption (acts as shield)
                float absorb = 6 + level * 0.6f;
                player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, (int)(absorb/2), false, true));
                ParticleUtil.playerAura(world, player, ParticleUtil.dust(0.5f,0.4f,0.9f,1.5f), 25);
                component.setActiveData("creation_mode", "cannon");
            }
            case "cannon" -> {
                // Fire cannonball
                Vec3 look = player.getLookAngle();
                Vec3 target = player.getEyePosition().add(look.scale(10));
                List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(world, target, 1.5, player);
                float dmg = 8 + level * 0.6f;
                for (LivingEntity e : hits) { CombatUtil.dealDamage(e, player, dmg); CombatUtil.knockback(e, target, 2.0); }
                ParticleUtil.beam(world, player.getEyePosition(), target, 0.4, ParticleUtil.dust(0.5f,0.4f,0.9f,1.5f));
                ParticleUtil.burst(world, target, 30, ParticleTypes.CRIT, 0.3);
                component.setActiveData("creation_mode", "net");
            }
            case "net" -> {
                // Net — root nearest entity
                LivingEntity t = CombatUtil.getLookedAtEntity(player, 10);
                if (t != null) {
                    CombatUtil.root(t, CombatUtil.scaleCC(3, t instanceof ServerPlayer));
                    ParticleUtil.sphere(world, t.position().add(0,1,0), 1.2, 20, ParticleUtil.dust(0.5f,0.4f,0.9f,1f));
                }
                component.setActiveData("creation_mode", "shield");
            }
        }

        // Creation sparkle
        ParticleUtil.playerAura(world, player, ParticleUtil.dust(0.5f,0.3f,0.9f,1.2f), 8);
        setCooldown(component, level);
        return true;
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component) {
        if (player.tickCount % 20 == 0)
            ParticleUtil.playerAura((ServerLevel)player.level(), player, ParticleUtil.dust(0.5f,0.3f,0.9f,0.8f), 2);
    }
}
