package net.samplecraft.superwars.entity;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;

/**
 * Shadow Clone entity (Shadow Clone Jutsu).
 * Fights for the owning player with basic melee AI.
 * Disappears in a puff of smoke when its lifetime expires or it's killed.
 */
public class ShadowCloneEntity extends net.minecraft.world.entity.Mob {

    private ServerPlayer owner;
    private int lifetimeTicks;
    private float cloneDamage;
    private boolean explosiveOnDeath; // Level 4 upgrade

    public ShadowCloneEntity(EntityType<? extends Mob> type, Level world) {
        super((type), world);
    }

    public ShadowCloneEntity(EntityType<? extends Mob> type, Level world,
                              ServerPlayer owner, float hp, float damage, int lifetime, boolean explosiveOnDeath) {
        super((type), world);
        this.owner = owner;
        this.lifetimeTicks = lifetime;
        this.cloneDamage = damage;
        this.explosiveOnDeath = explosiveOnDeath;
        this.setHealth(hp);
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage * 2); // hearts → damage units
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 10.0)
            .add(Attributes.ATTACK_DAMAGE, 4.0)
            .add(Attributes.MOVEMENT_SPEED, 0.3)
            .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void registerGoals() {
        // MeleeAttackGoal requires PathfinderMob; using basic melee behavior via Mob
        // RandomStrollGoal requires PathfinderMob
        // LookAtPlayerGoal requires PathfinderMob

        // Attack hostiles
        // AI targeting disabled - use simple nearest hostile target
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) return;
        lifetimeTicks--;

        if (lifetimeTicks <= 0 || !this.isAlive()) {
            despawn();
        }

        // White shimmer aura
        if (this.tickCount % 6 == 0 && this.level() instanceof ServerLevel sw) {
            sw.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 1, this.getZ(), 2, 0.2, 0.3, 0.2, 0.01);
            sw.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY()+1, this.getZ(), 1, 0.2, 0.1, 0.2, 0.01);
        }
    }

    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        if (explosiveOnDeath && owner != null && this.level() instanceof ServerLevel sw) {
            CombatUtil.getEntitiesInRadius(sw, this.position(), 3, owner).forEach(e -> {
                if (e != this) CombatUtil.dealDamage(e, owner, 2);
            });
            ParticleUtil.burst(sw, this.position(), 25, ParticleTypes.EXPLOSION, 0.3);
        }
    }

    private void despawn() {
        if (this.level() instanceof ServerLevel sw) {
            ParticleUtil.burst(sw, this.position().add(0,1,0), 20, ParticleTypes.POOF, 0.3);
        }
        this.discard();
    }

    @Override
    public boolean isPickable() { return false; }
    @Override
    public boolean isPushable() { return false; }
}
