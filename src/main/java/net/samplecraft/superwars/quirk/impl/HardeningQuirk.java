package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;

import net.minecraft.resources.Identifier;
import java.util.List;

/** Quirk: Hardening (Eijiro Kirishima) */
public class HardeningQuirk extends Quirk {

    private static final float[] MANA = {0,10,10,9,9,8,8,7,7,6,5};
    private static final int[]   CD   = {0,60,55,50,45,40,35,30,25,20,15};

    private static final Identifier RESIST_MODIFIER = Identifier.fromNamespaceAndPath("superwars", "hardening_resist");
    private static final Identifier MELEE_MODIFIER  = Identifier.fromNamespaceAndPath("superwars", "hardening_melee");

    public HardeningQuirk() {
        super("hardening", "Hardening", QuirkTier.TRANSFORMATION);
        for (int i = 1; i <= 10; i++) { manaCostByLevel[i] = MANA[i]; cooldownByLevel[i] = CD[i]; }

        addSubAbility(new SubAbility("rock_burst", "Rock Burst",
                "While hardened: spiked stone shards outward (6 hearts, 4-block radius).", 4, 0) {
            { damage[1]=6; damage[2]=8; damage[3]=10;
              manaCost[1]=20; manaCost[2]=18; manaCost[3]=16;
              cooldown[1]=240; cooldown[2]=200; cooldown[3]=160; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (!c.isToggleActive("hardened")) { p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cMust be hardened!")); return false; }
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                ServerLevel w = (ServerLevel)p.level();
                List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(w, p.position(), 4, p);
                for (LivingEntity e : hits) { CombatUtil.dealDamage(e, p, getScaledDamage(lvl)); CombatUtil.knockback(e, p.position(), 1.5); }
                ParticleUtil.burst(w, p.position(), 50, ParticleTypes.CLOUD, 0.5);
                ParticleUtil.sphere(w, p.position(), 4, 30, ParticleUtil.dust(0.4f,0.4f,0.4f,1.5f));
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("hardened_dash", "Hardened Dash",
                "Charge 6 blocks while hardened: 8 hearts to entity in path.", 6, 1) {
            { damage[1]=8; damage[2]=10; damage[3]=12;
              manaCost[1]=22; manaCost[2]=20; manaCost[3]=18;
              cooldown[1]=260; cooldown[2]=220; cooldown[3]=180; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (!c.isToggleActive("hardened")) { p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cMust be hardened!")); return false; }
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                Vec3 look = p.getLookAngle().scale(1.8);
                p.setDeltaMovement(look); p.syncVelocity = true;
                c.setActiveData("hardened_dash_ticks", 6);
                c.setActiveData("hardened_dash_dmg", getScaledDamage(lvl));
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("unbreakable", "Unbreakable",
                "5s of maximum hardening: 60% resistance, immune to knockback.", 8, 2) {
            { manaCost[1]=35; manaCost[2]=30; manaCost[3]=25; cooldown[1]=500; cooldown[2]=450; cooldown[3]=400; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                c.setActiveData("unbreakable_ticks", 100 + (lvl-1)*20);
                ParticleUtil.playerAura((ServerLevel)p.level(), p, ParticleUtil.dust(0.5f,0.5f,0.5f,2f), 30);
                setCooldown(c, lvl);
                return true;
            }
        });

        addSubAbility(new SubAbility("red_gauntlet", "Red Gauntlet",
                "Ground shockwave crack: 10 blocks long, 8 hearts, 1s stun.", 10, 3) {
            { damage[1]=8; damage[2]=10; damage[3]=12;
              manaCost[1]=40; manaCost[2]=36; manaCost[3]=32;
              cooldown[1]=400; cooldown[2]=360; cooldown[3]=320; }
            @Override
            public boolean activate(ServerPlayer p, QuirkComponent c, int lvl) {
                if (!c.isToggleActive("hardened")) { p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cMust be hardened!")); return false; }
                if (isOnCooldown(c) || !consumeMana(p, lvl)) return false;
                ServerLevel w = (ServerLevel)p.level();
                Vec3 look = p.getLookAngle(); look = new Vec3(look.x, 0, look.z).normalize();
                for (int i = 1; i <= 10; i++) {
                    Vec3 pos = p.position().add(look.scale(i));
                    List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(w, pos, 1.5, p);
                    for (LivingEntity e : hits) {
                        CombatUtil.dealDamage(e, p, getScaledDamage(lvl));
                        CombatUtil.root(e, CombatUtil.scaleCC(1, e instanceof ServerPlayer));
                    }
                    ParticleUtil.ring(w, pos, 1, 8, ParticleUtil.dust(0.7f,0.1f,0.1f,1.5f), 0);
                }
                setCooldown(c, lvl);
                return true;
            }
        });
    }

    @Override
    public boolean activate(ServerPlayer player, QuirkComponent component, int held) {
        boolean hardened = component.isToggleActive("hardened");
        int level = component.getQuirkLevel();

        if (hardened) {
            // Deactivate
            component.setToggle("hardened", false);
            removeHardenedEffects(player, level);
            component.setCooldown("primary", (int)(cooldownByLevel[level] * net.samplecraft.superwars.config.SuperwarsConfig.get().cooldownMultiplier));
        } else {
            if (!checkCooldown(player, component)) return false;
            component.setToggle("hardened", true);
            applyHardenedEffects(player, level);
        }
        return true;
    }

    private void applyHardenedEffects(ServerPlayer player, int level) {
        // Resistance via attribute: 25% to 45% depending on level
        float resistBonus = 0.25f + (level - 1) * 0.022f;
        float meleBonus   = 0.30f + (level - 1) * 0.022f;
        var resist = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        var atk    = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (resist != null) { resist.removeModifier(RESIST_MODIFIER);
            resist.addOrUpdateTransientModifier(new AttributeModifier(RESIST_MODIFIER, resistBonus, AttributeModifier.Operation.ADD_VALUE)); }
        if (atk != null) { atk.removeModifier(MELEE_MODIFIER);
            atk.addOrUpdateTransientModifier(new AttributeModifier(MELEE_MODIFIER, meleBonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)); }
        // Speed penalty (removed at level 10)
        if (level < 10) player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, Integer.MAX_VALUE, 0, false, false));
    }

    private void removeHardenedEffects(ServerPlayer player, int level) {
        var resist = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        var atk    = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (resist != null) resist.removeModifier(RESIST_MODIFIER);
        if (atk != null)    atk.removeModifier(MELEE_MODIFIER);
        player.removeEffect(MobEffects.SLOWNESS);
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component) {
        ServerLevel w = (ServerLevel)player.level();

        if (component.isToggleActive("hardened")) {
            // Drain mana while active
            ManaComponent mana = ManaComponent.get(player);
            if (mana == null || !mana.consumeRaw(5f / 20f)) {
                component.setToggle("hardened", false);
                removeHardenedEffects(player, component.getQuirkLevel());
            } else if (player.tickCount % 8 == 0) {
                ParticleUtil.playerAura(w, player, ParticleUtil.dust(0.4f,0.4f,0.4f,1.2f), 4);
            }
        }

        // Hardened dash collision check
        Object dashTicks = component.getActiveData("hardened_dash_ticks");
        if (dashTicks instanceof Integer t && t > 0) {
            component.setActiveData("hardened_dash_ticks", t - 1);
            List<LivingEntity> hits = CombatUtil.getEntitiesInRadius(w, player.position(), 1.5, player);
            Object dashDamage = component.getActiveData("hardened_dash_dmg");
            float dmg = dashDamage instanceof Number number ? number.floatValue() : 0f;
            for (LivingEntity e : hits) CombatUtil.dealDamage(e, player, dmg);
        }

        // Unbreakable tick
        Object unTicks = component.getActiveData("unbreakable_ticks");
        if (unTicks instanceof Integer t && t > 0) {
            component.setActiveData("unbreakable_ticks", t - 1);
            // Add extra resistance
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 5, 2, false, false));
            if (player.tickCount % 5 == 0)
                ParticleUtil.playerAura(w, player, ParticleUtil.dust(0.8f,0.1f,0.1f,1.5f), 4);
        }
    }

    @Override
    public void removePassive(ServerPlayer player, QuirkComponent component) {
        component.setToggle("hardened", false);
        removeHardenedEffects(player, component.getQuirkLevel());
    }
}
