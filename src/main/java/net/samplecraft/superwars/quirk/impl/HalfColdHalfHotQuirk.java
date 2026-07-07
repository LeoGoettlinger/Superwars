package net.samplecraft.superwars.quirk.impl;

import net.minecraft.world.entity.LivingEntity;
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

/** Quirk: Half-Cold Half-Hot (Shoto Todoroki) */
public class HalfColdHalfHotQuirk extends Quirk {

    // Ice stats (tap)
    private static final float[] ICE_DAMAGE = {0,5,5.5f,6f,6.5f,7.5f,8f,8.5f,9f,9.5f,10f};
    // Fire stats (hold)
    private static final float[] FIRE_DAMAGE = {0,7,7.7f,8.4f,9.1f,10.5f,11.4f,12.3f,13.3f,14.4f,15.6f};
    private static final float[] MANA_ICE  = {0,25,24,23,22,21,20,19,18,17,16};
    private static final float[] MANA_FIRE = {0,28,27,26,25,24,23,22,21,20,18};
    private static final int[]   CD        = {0,160,155,150,145,140,130,120,110,105,100};

    public HalfColdHalfHotQuirk() {
        super("half_cold_half_hot", "Half-Cold Half-Hot", QuirkTier.EMITTER);
        for (int i = 1; i <= 10; i++) {
            damageByLevel[i] = ICE_DAMAGE[i]; manaCostByLevel[i] = MANA_ICE[i]; cooldownByLevel[i] = CD[i];
        }

        // Sub 1: Ice Barrier (Lv4)
        addSubAbility(new SubAbility("ice_barrier", "Ice Barrier",
                "Creates a semi-circle ice wall (4w x 3h) in front. Lasts 15s.", 4, 0) {
            { manaCost[1]=20; manaCost[2]=18; manaCost[3]=16;
              cooldown[1]=400; cooldown[2]=360; cooldown[3]=320; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent comp, int lvl) {
                if (isOnCooldown(comp) || !consumeMana(player, lvl)) return false;
                ServerLevel w = (ServerLevel)player.level();
                Vec3 pos = player.position();
                Vec3 look = player.getLookAngle();
                // Place ice blocks in an arc in front of the player
                for (int x = -2; x <= 2; x++) {
                    for (int y = 0; y < 3; y++) {
                        double angle = x * 0.4;
                        Vec3 offset = new Vec3(
                            look.x * 2 - look.z * x * 0.5,
                            y,
                            look.z * 2 + look.x * x * 0.5
                        );
                        net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(
                            pos.x + offset.x, pos.y + offset.y, pos.z + offset.z);
                        if (w.getBlockState(bp).isAir()) {
                            w.setBlock(bp, net.minecraft.world.level.block.Blocks.ICE.defaultBlockState(), 3);
                            // Schedule removal after 15s
                            scheduleBlockRemoval(w, bp, lvl >= 3 ? 400 : 300);
                        }
                    }
                }
                ParticleUtil.cone(w, pos.add(look.scale(2)), look, 3, 30, 40, ParticleTypes.SNOWFLAKE);
                setCooldown(comp, lvl);
                return true;
            }

            private void scheduleBlockRemoval(ServerLevel w, net.minecraft.core.BlockPos bp, int ticks) {
                // Use a world scheduled tick or a simple delayed task via world.scheduleBlockTick
                // Simplified: We store the position and tick in the world's pending tasks using
                // a light-weight approach via server tick events
                net.samplecraft.superwars.world.ScheduledBlockRemover.schedule(w, bp, ticks);
            }
        });

        // Sub 2: Flashfreeze (Lv6)
        addSubAbility(new SubAbility("flashfreeze", "Flashfreeze",
                "Instant 4-block radius ice burst — roots ALL entities for 2s.", 6, 1) {
            { damage[1]=3; damage[2]=4; damage[3]=5;
              manaCost[1]=25; manaCost[2]=22; manaCost[3]=20;
              cooldown[1]=300; cooldown[2]=260; cooldown[3]=220; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent comp, int lvl) {
                if (isOnCooldown(comp) || !consumeMana(player, lvl)) return false;
                ServerLevel w = (ServerLevel)player.level();
                Vec3 pos = player.position();
                List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(w, pos, 4, null); // null = includes allies
                for (LivingEntity e : hits) {
                    if (e == player) continue;
                    CombatUtil.dealDamage(e, player, getScaledDamage(lvl));
                    CombatUtil.root(e, CombatUtil.scaleCC(2, e instanceof ServerPlayer));
                    CombatUtil.applyEffect(e, MobEffects.SLOWNESS, 3, 3);
                }
                ParticleUtil.sphere(w, pos, 4, 60, ParticleTypes.SNOWFLAKE);
                ParticleUtil.shockwave(w, pos, 4, 3, ParticleTypes.SNOWFLAKE);
                setCooldown(comp, lvl);
                return true;
            }
        });

        // Sub 3: Prominence Burn (Lv8)
        addSubAbility(new SubAbility("prominence_burn", "Prominence Burn",
                "Massive fire column: 12 hearts + 3s fire, 8×3 area.", 8, 2) {
            { damage[1]=12; damage[2]=14; damage[3]=16;
              manaCost[1]=35; manaCost[2]=32; manaCost[3]=28;
              cooldown[1]=400; cooldown[2]=360; cooldown[3]=320; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent comp, int lvl) {
                if (isOnCooldown(comp) || !consumeMana(player, lvl)) return false;
                ServerLevel w = (ServerLevel)player.level();
                Vec3 origin = player.getEyePosition();
                Vec3 look = player.getLookAngle();
                List<LivingEntity> hits = CombatUtil.getEntitiesInCone(w, origin, look, 8, 20, player);
                for (LivingEntity e : hits) {
                    CombatUtil.dealDamage(e, player, getScaledDamage(lvl));
                    CombatUtil.ignite(e, 3);
                }
                ParticleUtil.cone(w, origin, look, 8, 20, 70, ParticleTypes.FLAME);
                ParticleUtil.cone(w, origin, look, 8, 20, 50, ParticleTypes.LAVA);
                setCooldown(comp, lvl);
                return true;
            }
        });

        // Sub 4: Heaven-Piercing Ice Wall (Lv10)
        addSubAbility(new SubAbility("ice_wall_heaven", "Heaven-Piercing Ice Wall",
                "Massive 10×8 ice wall. Permanent until broken.", 10, 3) {
            { manaCost[1]=40; manaCost[2]=36; manaCost[3]=32;
              cooldown[1]=600; cooldown[2]=540; cooldown[3]=480; }

            @Override
            public boolean activate(ServerPlayer player, QuirkComponent comp, int lvl) {
                if (isOnCooldown(comp) || !consumeMana(player, lvl)) return false;
                ServerLevel w = (ServerLevel)player.level();
                Vec3 pos = player.position();
                Vec3 look = player.getLookAngle();
                Vec3 wallBase = pos.add(look.scale(3));
                // Build 10-wide, 8-tall wall perpendicular to look direction
                Vec3 perp = new Vec3(-look.z, 0, look.x).normalize();
                for (int wx = -5; wx <= 5; wx++) {
                    for (int wy = 0; wy < 8; wy++) {
                        net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(
                            wallBase.x + perp.x*wx, wallBase.y + wy, wallBase.z + perp.z*wx);
                        if (w.getBlockState(bp).isAir()) {
                            w.setBlock(bp, net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState(), 3);
                        }
                    }
                }
                ParticleUtil.risingSpiral(w, wallBase, 5, 80, ParticleTypes.SNOWFLAKE, 8);
                setCooldown(comp, lvl);
                return true;
            }
        });
    }

    @Override
    public boolean activate(ServerPlayer player, QuirkComponent component, int held) {
        if (!checkCooldown(player, component)) return false;
        int level = component.getQuirkLevel();
        ServerLevel world = (ServerLevel)player.level();
        Vec3 origin = player.getEyePosition();
        Vec3 look = player.getLookAngle();

        boolean useIce = held < 20; // tap = ice, hold = fire

        if (useIce) {
            var mana = net.samplecraft.superwars.component.ManaComponent.get(player);
            if (mana == null || !mana.consume(MANA_ICE[level])) { sendNoManaMessage(player); return false; }
            // Ice attack
            double range = 8 + level * 0.5;
            List<LivingEntity> hits = CombatUtil.getEntitiesInCone(world, origin, look, range, 15, player);
            for (LivingEntity e : hits) {
                CombatUtil.dealDamage(e, player, ICE_DAMAGE[level] * net.samplecraft.superwars.config.SuperwarsConfig.get().quirkDamageMultiplier);
                int rootDur = level >= 10 ? 2 : 3;
                CombatUtil.applyEffect(e, MobEffects.SLOWNESS, CombatUtil.scaleCC(rootDur, e instanceof ServerPlayer), 3);
            }
            // Ice particles: white/blue snowflakes
            ParticleUtil.cone(world, origin, look, range, 15, 50, ParticleTypes.SNOWFLAKE);
            ParticleUtil.cone(world, origin, look, range, 15, 30, ParticleTypes.ITEM_SNOWBALL);
            // Right-side frost body effect
            ParticleUtil.playerAura(world, player, ParticleUtil.dust(0.8f,0.9f,1f,1.2f), 8);
        } else {
            var mana = net.samplecraft.superwars.component.ManaComponent.get(player);
            if (mana == null || !mana.consume(MANA_FIRE[level])) { sendNoManaMessage(player); return false; }
            // Fire attack
            double range = 7 + level * 0.4;
            List<LivingEntity> hits = CombatUtil.getEntitiesInCone(world, origin, look, range, 18, player);
            for (LivingEntity e : hits) {
                CombatUtil.dealDamage(e, player, FIRE_DAMAGE[level] * net.samplecraft.superwars.config.SuperwarsConfig.get().quirkDamageMultiplier);
                CombatUtil.ignite(e, 1 + level / 5);
            }
            // Fire particles: orange-red flames
            ParticleUtil.cone(world, origin, look, range, 18, 60, ParticleTypes.FLAME);
            ParticleUtil.cone(world, origin, look, range, 18, 30, ParticleTypes.LAVA);
            ParticleUtil.playerAura(world, player, ParticleUtil.dust(1f,0.4f,0f,1.2f), 8);
        }

        component.setCooldown("primary", (int)(CD[level] * net.samplecraft.superwars.config.SuperwarsConfig.get().cooldownMultiplier));
        return true;
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component) {
        // Idle: left side fire, right side ice particles every 15 ticks
        if (player.tickCount % 15 == 0) {
            ServerLevel w = (ServerLevel)player.level();
            Vec3 pos = player.position().add(0, 1, 0);
            Vec3 look = player.getLookAngle();
            Vec3 right = new Vec3(-look.z, 0, look.x).normalize().scale(0.4);
            // Right side: ice
            w.sendParticles(ParticleTypes.SNOWFLAKE, pos.x + right.x, pos.y + 0.5, pos.z + right.z, 2, 0.1, 0.1, 0.1, 0.01);
            // Left side: fire
            w.sendParticles(ParticleTypes.FLAME, pos.x - right.x, pos.y + 0.5, pos.z - right.z, 2, 0.1, 0.1, 0.1, 0.01);
        }
    }
}
