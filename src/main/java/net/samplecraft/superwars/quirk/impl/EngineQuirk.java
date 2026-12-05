package net.samplecraft.superwars.quirk.impl;
import net.minecraft.resources.Identifier;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
import java.util.UUID;

/** Quirk: Engine (Tenya Iida) */
public class EngineQuirk extends Quirk {

    private static final float[] MANA = {0,25,24,23,22,20,18,16,14,12,10};
    private static final int[]   CD   = {0,400,390,380,360,340,310,280,260,240,220};

    private static final Identifier SPEED_MODIFIER = Identifier.fromNamespaceAndPath("superwars", "engine_speed");

    public EngineQuirk() {
        super("engine", "Engine", QuirkTier.MUTATION);
        for (int i = 1; i <= 10; i++) {
            manaCostByLevel[i] = MANA[i]; cooldownByLevel[i] = CD[i];
        }

        addSubAbility(new SubAbility("recipro_extend", "Recipro Extend",
                "Extend next burst by 4 extra seconds.", 4, 0) {
            { manaCost[1]=10; cooldown[1]=300; cooldown[2]=260; cooldown[3]=220; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                c.setActiveData("recipro_extend_bonus", 4 * 20 + (lvl-1)*20);
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("jet_kick", "Jet Kick",
                "Running kick while sprinting: 7 hearts, 4-block knockback.", 6, 1) {
            { damage[1]=7; damage[2]=9; damage[3]=11;
              manaCost[1]=20; manaCost[2]=18; manaCost[3]=16;
              cooldown[1]=240; cooldown[2]=210; cooldown[3]=180; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                LivingEntity t = CombatUtil.getLookedAtEntity(p, 5);
                if (t != null) {
                    CombatUtil.dealDamage(t, p, getScaledDamage(lvl));
                    CombatUtil.knockback(t, p.position(), 2.5);
                    ParticleUtil.burst((ServerLevel)p.level(), t.position(), 20, ParticleTypes.CLOUD, 0.3);
                }
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("hyper_brake", "Hyper Brake",
                "Stop instantly, concussive blast: 5 hearts in 3-block radius.", 8, 2) {
            { damage[1]=5; damage[2]=7; damage[3]=9;
              manaCost[1]=22; manaCost[2]=20; manaCost[3]=18;
              cooldown[1]=260; cooldown[2]=230; cooldown[3]=200; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                p.setDeltaMovement(0,p.getDeltaMovement().y,0); p.syncVelocity = true;
                ServerLevel w = (ServerLevel)p.level();
                List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(w, p.position(), 3, p);
                for (LivingEntity e : hits) { CombatUtil.dealDamage(e, p, getScaledDamage(lvl)); CombatUtil.knockback(e, p.position(), 2.0); }
                ParticleUtil.shockwave(w, p.position(), 3, 3, ParticleTypes.CLOUD);
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("recipro_turbo", "Recipro Turbo",
                "Passive: speed accelerates continuously while sprinting (max ×4 at 10s+).", 10, 3) {
            { manaCost[1]=0; cooldown[1]=20; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) { return true; }
        });
    }

    @Override
    public boolean activate(ServerPlayer player, QuirkComponent component, int held) {
        if (!checkCooldown(player, component)) return false;
        int level = component.getQuirkLevel();
        if (!checkAndConsumeMana(player, level)) return false;

        // Burst duration: 5s base, grows with level
        int burstTicks = (100 + level * 10);
        Object bonus = component.getActiveData("recipro_extend_bonus");
        if (bonus instanceof Integer b) { burstTicks += b; component.clearActiveData("recipro_extend_bonus"); }

        component.setActiveData("recipro_burst_ticks", burstTicks);
        component.setActiveData("recipro_burst_level", level);
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, burstTicks, 3 + level/3, false, true));
        ParticleUtil.playerAura((ServerLevel)player.level(), player, ParticleUtil.dust(0.4f,0.7f,1f,1.2f), 15);
        setCooldown(component, level);
        return true;
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component) {
        ServerLevel w = (ServerLevel)player.level();
        Object burstTicks = component.getActiveData("recipro_burst_ticks");
        if (burstTicks instanceof Integer t && t > 0) {
            component.setActiveData("recipro_burst_ticks", t - 1);
            if (player.tickCount % 3 == 0)
                ParticleUtil.playerAura(w, player, ParticleUtil.dust(0.5f,0.8f,1f,1f), 3);
            if (t == 1) {
                // Burst ended — apply slowness penalty (reduced at higher levels)
                int penaltyLevel = component.getQuirkLevel();
                if (penaltyLevel < 10) {
                    int slow = Math.max(0, 3 - penaltyLevel/3);
                    if (slow > 0) player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, slow, false, true));
                }
            }
        }
        // Passive: blue exhaust particles while sprinting
        if (player.isSprinting() && player.tickCount % 4 == 0)
            ParticleUtil.playerAura(w, player, ParticleUtil.dust(0.5f,0.8f,1f,0.8f), 2);
    }

    @Override
    public void applyPassive(ServerPlayer player, QuirkComponent component) {
        // +15% base movement speed
        var attr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr != null) {
            attr.removeModifier(SPEED_MODIFIER);
            attr.addOrUpdateTransientModifier(new AttributeModifier(SPEED_MODIFIER, 0.15,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    @Override
    public void removePassive(ServerPlayer player, QuirkComponent component) {
        var attr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr != null) attr.removeModifier(SPEED_MODIFIER);
    }
}
