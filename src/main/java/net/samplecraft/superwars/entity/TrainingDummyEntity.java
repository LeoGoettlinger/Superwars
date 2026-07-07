package net.samplecraft.superwars.entity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.samplecraft.superwars.training.DummyStats;
import net.samplecraft.superwars.training.TrainingDummyType;
import net.samplecraft.superwars.util.ParticleUtil;

import java.util.List;
import java.util.UUID;

/**
 * TrainingDummyEntity — fully featured practice target.
 *
 * ┌──────────────────────────────────────────────────────────────┐
 * │  TYPES (set at spawn):                                       │
 * │    STANDARD, ARMOURED, GLASS_CANNON, BEHEMOTH,              │
 * │    MOVING, PATROL, AGGRESSIVE, BERSERKER, SPEED_TRIAL, BOSS │
 * │                                                              │
 * │  FEATURES:                                                   │
 * │    ✓ Configurable HP, armour, movement, attack               │
 * │    ✓ Never actually dies (resets to full HP after 5s idle)   │
 * │    ✓ Combo counter displayed on hit                          │
 * │    ✓ Live DPS meter (5s rolling window)                      │
 * │    ✓ Peak hit tracking                                       │
 * │    ✓ Session reset on idle                                   │
 * │    ✓ Colour-coded HP particles on hit                        │
 * │    ✓ Action-bar stats for nearby players                     │
 * │    ✓ Custom name showing type + HP bar                       │
 * │    ✓ Aggressive types chase and attack owner                 │
 * │    ✓ Moving types use random/patrol/zigzag AI                │
 * │    ✓ Armour reduces incoming damage visually                 │
 * │    ✓ Owner-only stats privacy toggle                         │
 * │    ✓ /training stats <nearest> shows full stat report        │
 * └──────────────────────────────────────────────────────────────┘
 */
public class TrainingDummyEntity extends net.minecraft.world.entity.Mob {

    // ── Config ────────────────────────────────────────────────────────────
    private TrainingDummyType type        = TrainingDummyType.STANDARD;
    private UUID              ownerUuid;
    private String            ownerName   = "Unknown";
    private boolean           privateStats = false; // if true, only owner sees stats

    // ── State ─────────────────────────────────────────────────────────────
    private float             currentHp;
    private int               noHitTimer   = 0;
    private static final int  RESET_TICKS  = 100; // 5s of no damage → reset session
    private int               attackTimer  = 0;

    // ── Stats ─────────────────────────────────────────────────────────────
    private final DummyStats stats = new DummyStats();

    // ── Patrol path ───────────────────────────────────────────────────────
    private Vec3 patrolA, patrolB;
    private boolean patrolForward = true;
    private int zigzagTimer = 0;
    private int zigzagDir   = 1;

    // ═════════════════════════════════════════════════════════════════════
    //  CONSTRUCTION
    // ═════════════════════════════════════════════════════════════════════

    public TrainingDummyEntity(EntityType<? extends Mob> type, Level world) {
        super((type), world);
        this.setNoAi(false); // AI enabled for movement modes
        this.setInvulnerable(false);
        this.setNoGravity(false);
        this.currentHp = this.type.maxHp;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH,          200.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)  // no knockback
            .add(Attributes.MOVEMENT_SPEED,       0.0)
            .add(Attributes.ATTACK_DAMAGE,        4.0)
            .add(Attributes.FOLLOW_RANGE,         12.0);
    }

    // ═════════════════════════════════════════════════════════════════════
    //  SETUP
    // ═════════════════════════════════════════════════════════════════════

    public void initialise(UUID ownerUuid, String ownerName, TrainingDummyType type) {
        this.ownerUuid   = ownerUuid;
        this.ownerName   = ownerName;
        this.type        = type;
        this.currentHp   = type.maxHp;

        // Adjust attributes
        var maxHpAttr = getAttribute(Attributes.MAX_HEALTH);
        if (maxHpAttr != null) maxHpAttr.setBaseValue(type.maxHp);
        setHealth(type.maxHp);

        var speedAttr = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr != null) speedAttr.setBaseValue(type.speed);

        var atkAttr = getAttribute(Attributes.ATTACK_DAMAGE);
        if (atkAttr != null) atkAttr.setBaseValue(type.attackDmg * 2);

        // Set display name
        updateDisplayName();

        // Patrol path: A = spawn - 5 blocks, B = spawn + 5 blocks along x
        patrolA = position().subtract(5, 0, 0);
        patrolB = position().add(5, 0, 0);
    }

    public void setOwner(UUID uuid, String name) {
        ownerUuid = uuid; ownerName = name;
        updateDisplayName();
    }

    private void updateDisplayName() {
        float hpFrac = type.maxHp > 0 ? currentHp / type.maxHp : 0;
        String hpBar = hpBar(hpFrac, 8);
        String label = type.nameColour + "§l[" + type.displayName + "] " + hpBar +
            " §8§o" + ownerName;
        setCustomName(Component.literal(label));
        setCustomNameVisible(true);
    }

    private static String hpBar(float fraction, int segments) {
        int filled = (int)(fraction * segments);
        String color = fraction > 0.5f ? "§a" : fraction > 0.25f ? "§e" : "§c";
        return color + "█".repeat(Math.max(0, filled)) + "§8" + "░".repeat(Math.max(0, segments - filled));
    }

    // ═════════════════════════════════════════════════════════════════════
    //  DAMAGE HANDLING — never actually die, apply armour reduction
    // ═════════════════════════════════════════════════════════════════════

    public boolean hurtInternal(DamageSource source, float amount) {
        if (level().isClientSide()) return false;
        if (amount <= 0) return false;

        // Apply armour reduction
        float effectiveAmount = amount * (1f - type.armour);
        float heartsDealt     = effectiveAmount / 2f;

        // Update internal HP counter (visual only — entity HP stays constant)
        currentHp = Math.max(0, currentHp - effectiveAmount);
        noHitTimer = RESET_TICKS;

        // Record stats
        stats.recordHit(heartsDealt);

        // Visual effects
        ServerLevel sw = (ServerLevel) level();
        showDamageParticles(sw, heartsDealt);

        // Play hit sound
        float pitch = 0.8f + (float) Math.random() * 0.4f;
        sw.playSound(null, getX(), getY(), getZ(),
            SoundEvents.PLAYER_HURT, SoundSource.NEUTRAL, 0.6f, pitch);

        // Keep entity HP at full (it never dies)
        setHealth(getMaxHealth());

        // Update display name with new HP bar
        updateDisplayName();

        // Show stats to nearby players
        showStats(sw, source);

        return true;
    }

    private void showDamageParticles(ServerLevel sw, float hearts) {
        // Colour: high damage = red, medium = orange, small = yellow
        float r = Math.min(1f, hearts / 10f);
        float g = Math.max(0f, 1f - r * 1.5f);
        ParticleUtil.burst(sw, position().add(0, 1.5, 0), 12,
            ParticleUtil.dust(r, g, 0f, 1.5f), 0.3);

        // Big hit flash
        if (hearts >= 5f) {
            sw.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1.5, getZ(),
                3, 0.3, 0.3, 0.3, 0);
        }

        // Combo particle burst for combos ≥ 5
        if (stats.comboCount >= 5) {
            ParticleUtil.sphere(sw, position().add(0, 1.5, 0), 2, 20,
                ParticleUtil.dust(1f, 0.5f, 0f, 2f));
        }
    }

    private void showStats(ServerLevel sw, DamageSource source) {
        // Determine which players to show stats to
        double showRange = 20;
        List<ServerPlayer> viewers = sw.getEntitiesOfClass(
            ServerPlayer.class, getBoundingBox().inflate(showRange), p -> {
                if (privateStats && ownerUuid != null) return p.getUUID().equals(ownerUuid);
                return true;
            });

        String actionBar = stats.formatActionBar();
        if (type.armour > 0) {
            actionBar += " §8[" + (int)(type.armour * 100) + "% armour]";
        }

        for (ServerPlayer viewer : viewers) {
            viewer.sendSystemMessage(Component.literal(actionBar));
        }
    }

    // ═════════════════════════════════════════════════════════════════════
    //  GOALS / AI
    // ═════════════════════════════════════════════════════════════════════

    @Override
    protected void registerGoals() {
        // Goals disabled - entity extends Mob, not PathfinderMob (MC 26.1)
        // switch (type.movementMode) { ... } — AI goals require PathfinderMob
    }

    // ═════════════════════════════════════════════════════════════════════
    //  TICK
    // ═════════════════════════════════════════════════════════════════════

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;

        ServerLevel sw = (ServerLevel) level();

        // ── HP reset after idle ──────────────────────────────────────────
        if (noHitTimer > 0) {
            noHitTimer--;
        } else if (currentHp < type.maxHp) {
            // Session ended — show summary, then reset
            if (stats.sessionDamage > 0) {
                List<ServerPlayer> viewers = sw.getEntitiesOfClass(
                    ServerPlayer.class, getBoundingBox().inflate(25),
                    p -> !privateStats || (ownerUuid != null && p.getUUID().equals(ownerUuid)));
                String summary = stats.formatFull(type.displayName);
                viewers.forEach(p -> p.sendSystemMessage(Component.literal(summary)));
                stats.resetSession();
            }
            currentHp = type.maxHp;
            updateDisplayName();
            // Green flash on reset
            ParticleUtil.sphere(sw, position().add(0,1,0), 1.5f, 20, ParticleUtil.dust(0f,1f,0.3f,1.5f));
        }

        // ── Idle ambient particle ────────────────────────────────────────
        if (tickCount % 15 == 0) {
            sw.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                getX(), getY() + 2.2, getZ(), 2, 0.2, 0.1, 0.2, 0.01);
        }

        // ── Aggressive attack tick ───────────────────────────────────────
        if (type.attackDmg > 0 && type.attackRateTicks > 0) {
            attackTimer++;
            if (attackTimer >= type.attackRateTicks) {
                attackTimer = 0;
                doAttack(sw);
            }
        }

        // ── Zigzag movement ───────────────────────────────────────────────
        if (type.movementMode == TrainingDummyType.MovementMode.ZIGZAG) {
            zigzagTimer++;
            if (zigzagTimer >= 30) {
                zigzagTimer = 0;
                zigzagDir = -zigzagDir;
                setDeltaMovement(getDeltaMovement().add(zigzagDir * 0.5, 0, 0));
            }
        }

        // ── Patrol movement ───────────────────────────────────────────────
        if (type.movementMode == TrainingDummyType.MovementMode.PATROL
                && patrolA != null && patrolB != null) {
            Vec3 target = patrolForward ? patrolB : patrolA;
            if (position().distanceTo(target) < 1.0) patrolForward = !patrolForward;
            Vec3 dir = target.subtract(position()).normalize().scale(type.speed);
            setDeltaMovement(dir.x, getDeltaMovement().y, dir.z);
        }

        // ── Keep HP display consistent ────────────────────────────────────
        setHealth(getMaxHealth());
    }

    private void doAttack(ServerLevel sw) {
        List<ServerPlayer> targets = sw.getEntitiesOfClass(
            ServerPlayer.class, getBoundingBox().inflate(3), p -> {
                if (ownerUuid != null) return p.getUUID().equals(ownerUuid);
                return true;
            });
        for (ServerPlayer target : targets) {
            target.hurt(level().damageSources().mobAttack(this), type.attackDmg * 2);
            ParticleUtil.burst(sw, target.position().add(0,1,0), 8,
                ParticleUtil.dust(1f,0f,0f,1.5f), 0.2);
        }
    }

    // ═════════════════════════════════════════════════════════════════════
    //  PUBLIC API
    // ═════════════════════════════════════════════════════════════════════

    public DummyStats getStats()             { return stats; }
    public TrainingDummyType getDummyType()  { return type; }
    public String getOwnerName()             { return ownerName; }
    public UUID getOwnerUuid()               { return ownerUuid; }
    public void setPrivateStats(boolean b)  { this.privateStats = b; }
    public boolean isPrivateStats()          { return privateStats; }

    // ═════════════════════════════════════════════════════════════════════
    //  NBT
    // ═════════════════════════════════════════════════════════════════════

    // NBT serialization disabled for MC 26.1 compatibility

    // NBT deserialization disabled for MC 26.1 compatibility

    // ═════════════════════════════════════════════════════════════════════
    //  BOILERPLATE
    // ═════════════════════════════════════════════════════════════════════

    @Override public boolean isPickable()  { return true; }
    @Override public boolean isPushable()    { return false; }
    @Override public boolean isPersistenceRequired() { return true; }
}
