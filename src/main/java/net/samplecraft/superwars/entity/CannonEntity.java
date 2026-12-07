package net.samplecraft.superwars.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;

import java.util.List;

/**
 * Yaoyorozu's Ultimate Cannon — auto-targeting turret entity.
 * Fires at nearby hostiles every N ticks.
 */
public class CannonEntity extends Mob {

    private ServerPlayer owner;
    private float shotDamage;
    private int lifetimeTicks;
    private int fireCooldown = 0;
    private static final int FIRE_RATE = 40; // every 2 seconds

    public CannonEntity(EntityType<? extends Mob> type, Level world) {
        super(type, world);
    }

    public CannonEntity(EntityType<? extends Mob> type, Level world,
                         ServerPlayer owner, float shotDamage, int lifetimeTicks) {
        super(type, world);
        this.owner = owner;
        this.shotDamage = shotDamage;
        this.lifetimeTicks = lifetimeTicks;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 20.0)
            .add(Attributes.ATTACK_DAMAGE, 4.0)
            .add(Attributes.MOVEMENT_SPEED, 0.0)
            .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) return;
        lifetimeTicks--;
        if (lifetimeTicks <= 0) { this.discard(); return; }

        fireCooldown--;
        if (fireCooldown <= 0 && this.level() instanceof ServerLevel sw) {
            // Find nearest hostile within 20 blocks
            List<LivingEntity> targets = CombatUtil.getEntitiesInRadius(sw, this.position(), 20, owner);
            if (!targets.isEmpty()) {
                LivingEntity target = targets.get(0);
                CombatUtil.dealDamage(target, owner, shotDamage);
                // Muzzle flash
                ParticleUtil.beam(sw, this.position().add(0,0.5,0), target.position().add(0,1,0), 0.4,
                    ParticleUtil.dust(0.5f,0.3f,0.8f,1.5f));
                ParticleUtil.burst(sw, target.position().add(0,1,0), 15, ParticleTypes.CRIT, 0.2);
                fireCooldown = FIRE_RATE;
            }
        }
    }

    @Override protected void registerGoals() {}
    @Override public boolean isPickable() { return true; }
    @Override public boolean isPushable() { return false; }
}
