package net.samplecraft.superwars.ability.universal;
import net.minecraft.network.chat.Component;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.SuperwarsConfig;
import net.samplecraft.superwars.entity.ShadowCloneEntity;
import net.samplecraft.superwars.registry.SuperwarsEntities;
import net.samplecraft.superwars.util.ParticleUtil;

import java.util.Random;

/** Universal Ability: Shadow Clone Jutsu (Naruto) */
public class ShadowCloneAbility extends UniversalAbility {

    public static final String ID = "shadow_clone";

    private static final int[]   CLONES   = {0, 2, 3, 4, 4};
    private static final float[] CLONE_HP = {0, 5f, 7f, 10f, 14f};
    private static final float[] CLONE_DMG= {0, 2f, 2.5f, 3f, 3.5f};
    private static final int[]   DURATION = {0, 300, 400, 500, 600}; // ticks
    private static final float[] MANA     = {0, 35f, 32f, 28f, 24f};
    private static final int[]   COOLDOWN = {0, 400, 360, 320, 280};
    private static final int[]   MP_COST  = {0, 120, 80, 180, 320};

    private static final Random RANDOM = new Random();

    public ShadowCloneAbility() {
        super(ID, "Shadow Clone Jutsu", "Creates smoke clones that fight for you.", 120, 4);
    }

    @Override
    public boolean activate(ServerPlayer player, QuirkComponent component, int upgradeLevel, int held) {
        if (component.isOnCooldown("ua_" + ID)) return false;

        ManaComponent mana = ManaComponent.get(player);
        if (mana == null) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§bNot enough Mana!"));
            return false;
        }

        ServerLevel world = (net.minecraft.server.level.ServerLevel) player.level();
        SuperwarsConfig cfg = SuperwarsConfig.get();
        int count = Math.min(CLONES[upgradeLevel], cfg.maxClonesPerPlayer);

        // Check global clone cap
        long currentClones = world.getEntitiesOfClass(ShadowCloneEntity.class,
            player.getBoundingBox().inflate(200), e -> true).size();
        if (currentClones >= cfg.maxClonesServerTotal) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cMax server clones reached!"));
            return false;
        }
        if (!mana.consume(MANA[upgradeLevel])) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§bNot enough Mana!"));
            return false;
        }

        // Spawn smoke burst
        ParticleUtil.burst(world, player.position().add(0, 1, 0), 40, ParticleTypes.POOF, 0.4);

        for (int i = 0; i < count; i++) {
            double angle = (2 * Math.PI * i) / count;
            Vec3 offset = new Vec3(Math.cos(angle) * 2, 0, Math.sin(angle) * 2);
            Vec3 spawnPos = player.position().add(offset);

            ShadowCloneEntity clone = new ShadowCloneEntity(
                SuperwarsEntities.SHADOW_CLONE, world, player,
                CLONE_HP[upgradeLevel], CLONE_DMG[upgradeLevel],
                DURATION[upgradeLevel], upgradeLevel >= 4
            );
            clone.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
            world.addFreshEntity(clone);
            ParticleUtil.burst(world, spawnPos.add(0, 1, 0), 15, ParticleTypes.POOF, 0.2);
        }

        component.setCooldown("ua_" + ID, (int)(COOLDOWN[upgradeLevel] * SuperwarsConfig.get().cooldownMultiplier));
        return true;
    }

    @Override public int getMpUpgradeCost(int l) { return l<MP_COST.length?MP_COST[l]:320; }
    @Override public float getManaCost(int l)     { return MANA[Math.min(l,4)]; }
    @Override public int getCooldownTicks(int l)  { return COOLDOWN[Math.min(l,4)]; }
    @Override public float getDamage(int l)        { return CLONE_DMG[Math.min(l,4)]; }
}
