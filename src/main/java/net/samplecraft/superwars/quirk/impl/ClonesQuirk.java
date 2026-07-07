package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;
import net.samplecraft.superwars.entity.*;
import net.samplecraft.superwars.quirk.base.*;
import net.samplecraft.superwars.registry.*;
import net.samplecraft.superwars.util.*;
import java.util.*;

public class ClonesQuirk extends Quirk {
    public ClonesQuirk() {
        super("clones", "Clones", QuirkTier.EMITTER);
        for (int i = 1; i <= 10; i++) {
            manaCostByLevel[i] = 30f - i;
            cooldownByLevel[i] = 400 - i * 20;
        }
        addSubAbility(new SubAbility("giant_clone", "Giant Clone", "One massive clone: 30 HP + 7 hearts melee.", 4, 0) {
            {
                manaCost[1] = 30; manaCost[2] = 27; manaCost[3] = 24;
                cooldown[1] = 400; cooldown[2] = 360; cooldown[3] = 320;
            }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int l) {
                if (isOnCooldown(c) || !consumeMana(p, l)) return false;
                ShadowCloneEntity giant = new ShadowCloneEntity(
                    SuperwarsEntities.SHADOW_CLONE, (ServerLevel) p.level(), p, 30, 7, 600 + (l - 1) * 60, false
                );
                Vec3 look = p.getLookAngle();
                giant.setPos(p.getX() + look.x * 3, p.getY() + look.y * 3, p.getZ() + look.z * 3);
                ((ServerLevel) p.level()).addFreshEntity(giant);
                ParticleUtil.burst((ServerLevel) p.level(), giant.position().add(0, 1, 0), 30,
                    ParticleUtil.dust(0.5f, 0.8f, 1f, 1.5f), 0.4);
                SoundUtil.cloneSpawn(p);
                setCooldown(c, l);
                return true;
            }
        });
        addSubAbility(new SubAbility("clone_sacrifice", "Clone Sacrifice", "Detonates all current clones: 6 hearts each.", 6, 1) {
            {
                damage[1] = 6; damage[2] = 8; damage[3] = 10;
                manaCost[1] = 10;
                cooldown[1] = 200; cooldown[2] = 170; cooldown[3] = 140;
            }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int l) {
                if (isOnCooldown(c) || !consumeMana(p, l)) return false;
                ((ServerLevel) p.level()).getEntitiesOfClass(
                    ShadowCloneEntity.class, p.getBoundingBox().inflate(30), e -> true
                ).forEach(clone -> {
                    CombatUtil.getEntitiesInRadius((ServerLevel) p.level(), clone.position(), 3, p)
                        .forEach(e -> CombatUtil.dealDamage(e, p, getScaledDamage(l)));
                    ParticleUtil.burst((ServerLevel) p.level(), clone.position().add(0, 1, 0), 20,
                        ParticleTypes.EXPLOSION, 0.4);
                    clone.discard();
                });
                SoundUtil.cloneSpawn(p);
                setCooldown(c, l);
                return true;
            }
        });
        addSubAbility(new SubAbility("clone_army", "Clone Army", "12 small clones for 15s.", 8, 2) {
            {
                manaCost[1] = 40; manaCost[2] = 36; manaCost[3] = 32;
                cooldown[1] = 600; cooldown[2] = 540; cooldown[3] = 480;
            }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int l) {
                if (isOnCooldown(c) || !consumeMana(p, l)) return false;
                ServerLevel w = (ServerLevel) p.level();
                for (int i = 0; i < 12; i++) {
                    double a = Math.PI * 2 / 12 * i;
                    ShadowCloneEntity clone = new ShadowCloneEntity(
                        SuperwarsEntities.SHADOW_CLONE, w, p, 7, 3, 300 + (l - 1) * 30, false
                    );
                    Vec3 cp = p.position().add(Math.cos(a) * 3, 0, Math.sin(a) * 3);
                    clone.setPos(cp.x, cp.y, cp.z);
                    w.addFreshEntity(clone);
                }
                ParticleUtil.sphere(w, p.position().add(0, 1, 0), 4, 50, ParticleUtil.dust(0.5f, 0.8f, 1f, 1.5f));
                SoundUtil.cloneSpawn(p);
                setCooldown(c, l);
                return true;
            }
        });
        addSubAbility(new SubAbility("ecto_flood", "Ecto Flood", "20 clones for 10s — absolute chaos.", 10, 3) {
            {
                manaCost[1] = 65; manaCost[2] = 58; manaCost[3] = 52;
                cooldown[1] = 800; cooldown[2] = 720; cooldown[3] = 640;
            }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int l) {
                if (isOnCooldown(c) || !consumeMana(p, l)) return false;
                ServerLevel w = (ServerLevel) p.level();
                int cap = net.samplecraft.superwars.config.SuperwarsConfig.get().maxClonesServerTotal;
                int count = Math.min(20, cap);
                for (int i = 0; i < count; i++) {
                    double a = Math.random() * 2 * Math.PI;
                    double r = Math.random() * 4 + 1;
                    ShadowCloneEntity clone = new ShadowCloneEntity(
                        SuperwarsEntities.SHADOW_CLONE, w, p, 5, 2, 200, false
                    );
                    Vec3 cp = p.position().add(Math.cos(a) * r, 0, Math.sin(a) * r);
                    clone.setPos(cp.x, cp.y, cp.z);
                    w.addFreshEntity(clone);
                }
                SoundUtil.cloneSpawn(p);
                setCooldown(c, l);
                return true;
            }
        });
    }

    @Override
    public boolean activate(ServerPlayer player, QuirkComponent component, int held) {
        if (!checkCooldown(player, component)) return false;
        int lv = component.getQuirkLevel();
        if (!checkAndConsumeMana(player, lv)) return false;
        ServerLevel w = (ServerLevel) player.level();
        int count = 3 + lv / 3;
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 / count * i;
            ShadowCloneEntity clone = new ShadowCloneEntity(
                SuperwarsEntities.SHADOW_CLONE, w, player, 7, 3, 400 + lv * 20, false
            );
            Vec3 cp = player.position().add(Math.cos(a) * 2, 0, Math.sin(a) * 2);
            clone.setPos(cp.x, cp.y, cp.z);
            w.addFreshEntity(clone);
        }
        ParticleUtil.sphere(w, player.position().add(0, 1, 0), 3, 40, ParticleUtil.dust(0.5f, 0.8f, 1f, 1.5f));
        SoundUtil.cloneSpawn(player);
        setCooldown(component, lv);
        return true;
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component) {
        if (player.tickCount % 15 == 0)
            ParticleUtil.playerAura((ServerLevel) player.level(), player,
                ParticleUtil.dust(0.5f, 0.8f, 1f, 0.6f), 2);
    }
}
