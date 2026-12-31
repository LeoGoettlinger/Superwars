package net.samplecraft.superwars.util;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.samplecraft.superwars.config.SuperwarsConfig;

import java.util.List;
import java.util.function.Predicate;

/**
 * Combat utility methods shared across all Quirk implementations.
 */
public class CombatUtil {

    /** Deal custom Quirk damage (bypasses vanilla damage source for display only). */
    public static void dealDamage(LivingEntity target, ServerPlayer source, float hearts) {
        if (target == source || !Float.isFinite(hearts) || hearts <= 0) return; // no self-damage/invalid damage
        float healthBefore = target.getHealth();
        boolean applied = target.hurt(
            source.level().damageSources().playerAttack(source), hearts * 2f  // 1 heart = 2 damage
        );
        if (applied) {
            float actualHearts = Math.max(0f, healthBefore - target.getHealth()) / 2f;
            if (actualHearts > 0) {
                net.samplecraft.superwars.stats.PlayerStatsManager.onDamageDealt(source.getUUID(), actualHearts);
            }
        }
    }

    /** Knockback a target away from a source point. */
    public static void knockback(LivingEntity target, Vec3 source, double strength) {
        Vec3 dir = target.position().subtract(source).normalize();
        target.setDeltaMovement(dir.scale(strength).add(0, 0.3, 0));
        target.syncVelocity = true;
    }

    /** Apply a status effect to a LivingEntity. Duration in seconds. */
    public static void applyEffect(LivingEntity entity, net.minecraft.core.Holder<MobEffect> effect, int durationSeconds, int amplifier) {
        entity.addEffect(new MobEffectInstance(effect, durationSeconds * 20, amplifier, false, true));
    }

    /** Apply slowness (roots if amplifier >= 4 in vanilla behaviour). */
    public static void root(LivingEntity entity, int durationSeconds) {
        applyEffect(entity, MobEffects.SLOWNESS, durationSeconds, 5);
    }

    /** Apply blindness. */
    public static void blind(LivingEntity entity, int durationSeconds) {
        applyEffect(entity, MobEffects.BLINDNESS, durationSeconds, 0);
    }

    /** Apply nausea. */
    public static void nausea(LivingEntity entity, int durationSeconds) {
        applyEffect(entity, MobEffects.NAUSEA, durationSeconds, 0);
    }

    /** Apply weakness. */
    public static void weaken(LivingEntity entity, int durationSeconds, int amplifier) {
        applyEffect(entity, MobEffects.WEAKNESS, durationSeconds, amplifier);
    }

    /** Apply poison. */
    public static void poison(LivingEntity entity, int durationSeconds, int amplifier) {
        applyEffect(entity, MobEffects.POISON, durationSeconds, amplifier);
    }

    /** Apply fire for N seconds (vanilla fire ticks). */
    public static void ignite(LivingEntity entity, int seconds) {
        entity.igniteForSeconds(seconds);
    }

    /** Launch entity upward with a given vertical force. */
    public static void launchUp(LivingEntity entity, double force) {
        Vec3 v = entity.getDeltaMovement();
        entity.setDeltaMovement(v.x, force, v.z);
        entity.syncVelocity = true;
    }

    /** Get all LivingEntities in a sphere, excluding the source player. */
    public static List<LivingEntity> getEntitiesInRadius(ServerLevel world, Vec3 center,
                                                           double radius, ServerPlayer source) {
        AABB box = new AABB(
            center.x - radius, center.y - radius, center.z - radius,
            center.x + radius, center.y + radius, center.z + radius
        );
        return world.getEntitiesOfClass(LivingEntity.class, box,
            e -> e != source && e.distanceToSqr(center) <= radius * radius);
    }

    /** Get all LivingEntities in a cone from origin toward direction. */
    public static List<LivingEntity> getEntitiesInCone(ServerLevel world, Vec3 origin,
                                                         Vec3 direction, double length,
                                                         double halfAngleDeg,
                                                         ServerPlayer source) {
        AABB box = new AABB(
            origin.x - length, origin.y - length, origin.z - length,
            origin.x + length, origin.y + length, origin.z + length
        );
        Vec3 norm = direction.normalize();
        double cosAngle = Math.cos(Math.toRadians(halfAngleDeg));
        return world.getEntitiesOfClass(LivingEntity.class, box, e -> {
            if (e == source) return false;
            Vec3 toEntity = e.position().subtract(origin).normalize();
            return norm.dot(toEntity) >= cosAngle;
        });
    }

    /** Scale CC duration based on whether target is a player (PvP reduction). */
    public static int scaleCC(int baseDurationSeconds, boolean targetIsPlayer) {
        if (targetIsPlayer) {
            return (int)(baseDurationSeconds * SuperwarsConfig.get().pvpCcDurationMultiplier);
        }
        return baseDurationSeconds;
    }

    /** Check line of sight between two entities. */
    public static boolean hasLineOfSight(ServerLevel world, Vec3 from, Vec3 to) {
        return world.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, (net.minecraft.world.entity.Entity)null)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /** Get the entity the player is looking at, up to maxDistance blocks. */
    public static LivingEntity getLookedAtEntity(ServerPlayer player, double maxDistance) {
        Vec3 start = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = start.add(look.scale(maxDistance));

        AABB searchBox = new AABB(start, end).inflate(1.0);
        ServerLevel world = (net.minecraft.server.level.ServerLevel) player.level();
        List<LivingEntity> candidates = world.getEntitiesOfClass(LivingEntity.class, searchBox,
            e -> e != player);

        LivingEntity closest = null;
        double minDist = Double.MAX_VALUE;
        for (LivingEntity e : candidates) {
            // Check if the entity's bounding box intersects the look ray
            if (e.getBoundingBox().inflate(0.3).intersects(start, end)) {
                double d = e.distanceToSqr(player);
                if (d < minDist) {
                    minDist = d;
                    closest = e;
                }
            }
        }
        return closest;
    }
}
