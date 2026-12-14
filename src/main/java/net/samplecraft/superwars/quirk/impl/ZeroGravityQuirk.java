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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Quirk: Zero Gravity (Ochaco Uraraka) */
public class ZeroGravityQuirk extends Quirk {

    // Key: entity UUID → ticks remaining floating
    private static final Map<UUID, Integer> FLOATING_ENTITIES = new ConcurrentHashMap<>();

    /** Drop entity references when their source world is unloaded. */
    public static void clearAllState() { FLOATING_ENTITIES.clear(); }

    private static final float[] MANA = {0,20,19,18,17,16,15,14,13,12,10};
    private static final int[]   CD   = {0,240,230,220,210,200,190,180,170,160,150};

    public ZeroGravityQuirk() {
        super("zero_gravity", "Zero Gravity", QuirkTier.EMITTER);
        for (int i = 1; i <= 10; i++) {
            damageByLevel[i] = 0; manaCostByLevel[i] = MANA[i]; cooldownByLevel[i] = CD[i];
        }

        // Sub 1: Meteora (Lv4)
        addSubAbility(new SubAbility("meteora", "Meteora",
                "Slams all floating targets down instantly for 8 hearts impact.", 4, 0) {
            { manaCost[1]=15; manaCost[2]=12; manaCost[3]=10;
              cooldown[1]=200; cooldown[2]=180; cooldown[3]=160; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent comp, int lvl) {
                if (isOnCooldown(comp) || !consumeMana(player, lvl)) return false;
                ServerLevel w = (ServerLevel)player.level();
                List<UUID> toRemove = new ArrayList<>();
                for (Map.Entry<UUID, Integer> entry : FLOATING_ENTITIES.entrySet()) {
                    net.minecraft.world.entity.Entity e = w.getEntity(entry.getKey());
                    if (e instanceof LivingEntity le) {
                        // Slam them down
                        le.setDeltaMovement(le.getDeltaMovement().x, -2.0, le.getDeltaMovement().z);
                        le.syncVelocity = true;
                        CombatUtil.dealDamage(le, player, 8 + (lvl - 1) * 2f);
                        toRemove.add(entry.getKey());
                    }
                }
                toRemove.forEach(FLOATING_ENTITIES::remove);
                setCooldown(comp, lvl);
                return true;
            }
        });

        // Sub 2: Zero-G Burst (Lv6)
        addSubAbility(new SubAbility("zerog_burst", "Zero-G Burst",
                "Launch self up 6 blocks, shockwave on landing: 5 hearts in 4 blocks.", 6, 1) {
            { manaCost[1]=20; manaCost[2]=18; manaCost[3]=16;
              cooldown[1]=300; cooldown[2]=260; cooldown[3]=220; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent comp, int lvl) {
                if (isOnCooldown(comp) || !consumeMana(player, lvl)) return false;
                player.setDeltaMovement(player.getDeltaMovement().x, 1.2, player.getDeltaMovement().z);
                player.syncVelocity = true;
                // On landing, deal damage (tracked via fall damage flag or scheduled check)
                comp.setActiveData("zerog_burst_pending", true);
                setCooldown(comp, lvl);
                return true;
            }
        });

        // Sub 3: Anti-Gravity Field (Lv8)
        addSubAbility(new SubAbility("anti_gravity_field", "Anti-Gravity Field",
                "Toggle: 6-block radius, all entities float. Costs 15 Mana/s.", 8, 2) {
            { manaCost[1]=0; cooldown[1]=100; cooldown[2]=100; cooldown[3]=100; }

            @Override
            public String getToggleKey() { return "anti_gravity_field"; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent comp, int lvl) {
                boolean active = comp.isToggleActive("anti_gravity_field");
                comp.setToggle("anti_gravity_field", !active);
                return true;
            }

            @Override
            public void tickActive(ServerPlayer player, QuirkComponent comp, int lvl) {
                if (!comp.isToggleActive("anti_gravity_field")) return;
                var mana = net.samplecraft.superwars.component.ManaComponent.get(player);
                if (mana == null || !mana.consumeRaw(15f / 20f)) {
                    comp.setToggle("anti_gravity_field", false);
                    return;
                }
                ServerLevel w = (ServerLevel)player.level();
                List<LivingEntity> nearby = CombatUtil.getEntitiesInRadius(w, player.position(), 6, player);
                for (LivingEntity e : nearby) {
                    // Float them upward slowly
                    Vec3 v = e.getDeltaMovement();
                    if (v.y < 0.15) {
                        e.setDeltaMovement(v.x, 0.15, v.z);
                        e.syncVelocity = true;
                    }
                    FLOATING_ENTITIES.put(e.getUUID(), 20);
                }
                if (player.tickCount % 5 == 0)
                    ParticleUtil.sphere(w, player.position(), 6, 15, ParticleUtil.dust(1f,0.7f,0.8f,1f));
            }
        });

        // Sub 4: Comet Home (Lv10)
        addSubAbility(new SubAbility("comet_home", "Comet Home",
                "Launch at a target 30 blocks away: 10 hearts on collision.", 10, 3) {
            { manaCost[1]=35; manaCost[2]=30; manaCost[3]=25;
              cooldown[1]=400; cooldown[2]=360; cooldown[3]=320; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent comp, int lvl) {
                if (isOnCooldown(comp) || !consumeMana(player, lvl)) return false;
                Vec3 look = player.getLookAngle().scale(2.5);
                player.setDeltaMovement(look);
                player.syncVelocity = true;
                comp.setActiveData("comet_home_ticks", 12);
                comp.setActiveData("comet_home_damage", 10 + (lvl-1)*2f);
                setCooldown(comp, lvl);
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
        int maxTargets = level >= 10 ? 3 : 1;
        LivingEntity target = CombatUtil.getLookedAtEntity(player, 8 + level * 0.7);

        if (target != null) {
            int floatTicks = (100 + level * 20); // 5s-15s
            FLOATING_ENTITIES.put(target.getUUID(), floatTicks);
            // Apply levitation
            CombatUtil.applyEffect(target, MobEffects.LEVITATION, floatTicks / 20, 1);
            // Pink aura
            ParticleUtil.sphere(world, target.position().add(0,1,0), 1.2, 20, ParticleUtil.dust(1f,0.6f,0.8f,1.2f));
        }

        // Pink fingertip sparkle
        ParticleUtil.playerAura(world, player, ParticleUtil.dust(1f,0.6f,0.8f,1f), 6);
        setCooldown(component, level);
        return true;
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component) {
        ServerLevel world = (ServerLevel)player.level();

        // Tick floating entities
        FLOATING_ENTITIES.entrySet().removeIf(entry -> {
            net.minecraft.world.entity.Entity e = world.getEntity(entry.getKey());
            if (e instanceof LivingEntity le) {
                entry.setValue(entry.getValue() - 1);
                // Small pink aura every 5 ticks
                if (player.tickCount % 5 == 0)
                    ParticleUtil.sphere(world, le.position().add(0,1,0), 0.8, 5, ParticleUtil.dust(1f,0.6f,0.8f,0.8f));
                if (entry.getValue() <= 0) {
                    le.removeEffect(MobEffects.LEVITATION);
                    return true;
                }
            }
            return false;
        });

        // Anti-gravity field tick
        if (component.isToggleActive("anti_gravity_field")) {
            for (SubAbility sa : getSubAbilities()) {
                if (sa.getId().equals("anti_gravity_field")) {
                    sa.tickActive(player, component, component.getSubAbilityLevel("anti_gravity_field"));
                    break;
                }
            }
        }

        // Comet home tick
        Object cometTicks = component.getActiveData("comet_home_ticks");
        if (cometTicks instanceof Integer t && t > 0) {
            component.setActiveData("comet_home_ticks", t - 1);
            // Check for entity collision
            List<LivingEntity> nearby = CombatUtil.getEntitiesInRadius(world, player.position(), 1.5, player);
            if (!nearby.isEmpty()) {
                float dmg = (float)(double)component.getActiveData("comet_home_damage");
                for (LivingEntity e : nearby) CombatUtil.dealDamage(e, player, dmg);
                component.clearActiveData("comet_home_ticks");
            }
        }
    }

    @Override
    public void applyPassive(ServerPlayer player, QuirkComponent component) {
        // -30% fall damage via attribute is simulated; handled in mixin
    }
}
