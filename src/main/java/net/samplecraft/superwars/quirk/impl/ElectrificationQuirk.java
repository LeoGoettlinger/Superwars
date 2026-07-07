package net.samplecraft.superwars.quirk.impl;

import net.minecraft.world.entity.LivingEntity;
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

/** Quirk: Electrification (Denki Kaminari) */
public class ElectrificationQuirk extends Quirk {

    private static final float[] DAMAGE = {0,6,6.6f,7.2f,7.8f,9f,9.7f,10.5f,11.4f,12.3f,13.3f};
    private static final float[] MANA   = {0,25,24,23,22,20,18,16,14,12,10};
    private static final int[]   CD     = {0,200,195,190,185,175,165,150,140,130,120};

    public ElectrificationQuirk() {
        super("electrification", "Electrification", QuirkTier.EMITTER);
        for (int i = 1; i <= 10; i++) {
            damageByLevel[i] = DAMAGE[i]; manaCostByLevel[i] = MANA[i]; cooldownByLevel[i] = CD[i];
        }

        addSubAbility(new SubAbility("discharge_bolt","Discharge Bolt","Lightning bolt: 10 hearts + chain to nearby.",4,0){
            {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=25;manaCost[2]=22;manaCost[3]=20;cooldown[1]=220;cooldown[2]=190;cooldown[3]=160;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                LivingEntity t=CombatUtil.getLookedAtEntity(p,12);
                if(t!=null){
                    CombatUtil.dealDamage(t,p,getScaledDamage(l));
                    // Chain lightning to nearby
                    CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),t.position(),3,p).forEach(e->{
                        if(e!=t) CombatUtil.dealDamage(e,p,2);
                    });
                    ParticleUtil.electricArc((ServerLevel)p.level(),p.getEyePosition(),t.position().add(0,1,0),8,ParticleTypes.ELECTRIC_SPARK);
                }
                setCooldown(c,l);return true;}
        });

        addSubAbility(new SubAbility("indiscriminate_shock","Indiscriminate Shock","Full room discharge: 8 hearts in 12 blocks, triggers Whacky.",6,1){
            {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=35;manaCost[2]=30;manaCost[3]=25;cooldown[1]=400;cooldown[2]=360;cooldown[3]=300;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();
                CombatUtil.getEntitiesInRadius(w,p.position(),12,p).forEach(e->{
                    CombatUtil.dealDamage(e,p,getScaledDamage(l)); CombatUtil.applyEffect(e, MobEffects.SLOWNESS,3,1);
                });
                ParticleUtil.sphere(w,p.position(),12,80,ParticleTypes.ELECTRIC_SPARK);
                // Trigger Whacky mode
                c.setActiveData("whacky_ticks",100); p.addEffect(new MobEffectInstance(MobEffects.NAUSEA,100,0,false,true));
                setCooldown(c,l);return true;}
        });

        addSubAbility(new SubAbility("lightning_conductor","Lightning Conductor","6s lightning rod: absorb electric damage as Mana.",8,2){
            {manaCost[1]=20;manaCost[2]=18;manaCost[3]=15;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                c.setActiveData("conductor_ticks",120+(l-1)*20);
                ParticleUtil.playerAura((ServerLevel)p.level(),p,ParticleTypes.ELECTRIC_SPARK,20);
                setCooldown(c,l);return true;}
        });

        addSubAbility(new SubAbility("thunderclap","Thunderclap","Charged storm-bolt: 14 hearts, 5-wide lightning beam.",10,3){
            {damage[1]=14;damage[2]=17;damage[3]=20;manaCost[1]=45;manaCost[2]=40;manaCost[3]=35;cooldown[1]=500;cooldown[2]=450;cooldown[3]=400;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
                CombatUtil.getEntitiesInCone(w,p.getEyePosition(),look,20,10,p).forEach(e->{
                    CombatUtil.dealDamage(e,p,getScaledDamage(l)); CombatUtil.ignite(e,2);
                });
                ParticleUtil.cone(w,p.getEyePosition(),look,20,10,70,ParticleTypes.ELECTRIC_SPARK);
                ParticleUtil.cone(w,p.getEyePosition(),look,20,10,40,ParticleUtil.dust(1f,1f,0.3f,1.5f));
                setCooldown(c,l);return true;}
        });
    }

    @Override
    public boolean activate(ServerPlayer player, QuirkComponent component, int held) {
        if (!checkCooldown(player, component)) return false;
        int lv = component.getQuirkLevel();
        if (!checkAndConsumeMana(player, lv)) return false;
        ServerLevel w = (ServerLevel)player.level();

        boolean overload = held >= 20; // 1 second = overload
        double radius = overload ? (5 + lv * 0.4) * 2 : 5 + lv * 0.4;
        float dmg = getScaledDamage(lv) * (overload ? 2f : 1f);

        CombatUtil.getEntitiesInRadius(w, player.position(), radius, player).forEach(e -> {
            CombatUtil.dealDamage(e, player, dmg);
            CombatUtil.applyEffect(e, MobEffects.SLOWNESS, CombatUtil.scaleCC(2, e instanceof ServerPlayer), 1);
        });

        ParticleUtil.sphere(w, player.position(), radius, 60, ParticleTypes.ELECTRIC_SPARK);
        ParticleUtil.playerAura(w, player, ParticleUtil.dust(1f,1f,0.2f,1.5f), 20);

        if (overload) {
            int whackyDur = lv >= 10 ? 60 : 100;
            component.setActiveData("whacky_ticks", whackyDur);
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, whackyDur, 0, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, whackyDur, 2, false, true));
        }

        setCooldown(component, lv);
        return true;
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component) {
        ServerLevel w = (ServerLevel)player.level();
        if (player.tickCount % 8 == 0)
            ParticleUtil.playerAura(w, player, ParticleTypes.ELECTRIC_SPARK, 2);

        // Whacky mode
        Object wt = component.getActiveData("whacky_ticks");
        if (wt instanceof Integer t && t > 0) component.setActiveData("whacky_ticks", t - 1);

        // Conductor tick
        Object ct = component.getActiveData("conductor_ticks");
        if (ct instanceof Integer t && t > 0) {
            component.setActiveData("conductor_ticks", t - 1);
            if (player.tickCount % 5 == 0) ParticleUtil.playerAura(w, player, ParticleTypes.ELECTRIC_SPARK, 3);
        }
    }
}
