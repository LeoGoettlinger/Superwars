package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;

import net.minecraft.world.entity.LivingEntity;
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

/** Quirk: Acid (Mina Ashido) */
public class AcidQuirk extends Quirk {

    public AcidQuirk() {
        super("acid", "Acid", QuirkTier.EMITTER);
        float[] dmg  = {0,4,4.4f,4.8f,5.2f,6f,6.5f,7f,7.5f,8f,9f};
        float[] mana = {0,20,19,18,17,16,15,14,13,12,10};
        int[]   cd   = {0,160,155,150,145,140,130,120,110,105,100};
        for (int i=1;i<=10;i++){ damageByLevel[i]=dmg[i]; manaCostByLevel[i]=mana[i]; cooldownByLevel[i]=cd[i]; }

        addSubAbility(new SubAbility("acid_veil","Acid Veil","3-block radius acid puddle, 8s, 2 hearts/s.",4,0){
            { damage[1]=2;damage[2]=3;damage[3]=4; manaCost[1]=22;manaCost[2]=20;manaCost[3]=18; cooldown[1]=300;cooldown[2]=260;cooldown[3]=220; }
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                c.setActiveData("acid_puddle_ticks",160); c.setActiveData("acid_puddle_dps",getScaledDamage(l));
                setCooldown(c,l); return true; }
            @Override public void tickActive(ServerPlayer p,QuirkComponent c,int l){
                Object t=c.getActiveData("acid_puddle_ticks"); if(!(t instanceof Integer i))return;
                c.setActiveData("acid_puddle_ticks",i-1);
                if(i%20==0){
                    ServerLevel w=(ServerLevel)p.level();
                    List<LivingEntity> hits=CombatUtil.getEntitiesInRadius(w,p.position(),3,p);
                    float dps=(float)(double)c.getActiveData("acid_puddle_dps");
                    for(LivingEntity e:hits){ CombatUtil.dealDamage(e,p,dps); CombatUtil.poison(e,2,0); }
                    ParticleUtil.ring(w,p.position(),3,15,ParticleUtil.dust(0.9f,0.3f,0.8f,1f),0.05);
                }
                if(i<=0)c.clearActiveData("acid_puddle_ticks");
            }
        });

        addSubAbility(new SubAbility("acid_shot","Acid Shot","Concentrated projectile: 9 hearts + armour corrosion 15%/5s.",6,1){
            { damage[1]=9;damage[2]=11;damage[3]=13; manaCost[1]=25;manaCost[2]=22;manaCost[3]=20; cooldown[1]=220;cooldown[2]=190;cooldown[3]=160; }
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                LivingEntity t=CombatUtil.getLookedAtEntity(p,12);
                if(t!=null){ CombatUtil.dealDamage(t,p,getScaledDamage(l)); CombatUtil.applyEffect(t, net.minecraft.world.effect.MobEffects.WEAKNESS,5,0); }
                ParticleUtil.cone((ServerLevel)p.level(),p.getEyePosition(),p.getLookAngle(),12,5,20,ParticleUtil.dust(0.9f,0.3f,0.8f,1.2f));
                setCooldown(c,l); return true; }
        });

        addSubAbility(new SubAbility("acid_skate","Acid Skate","Toggle: +50% speed on acid trail for 6s.",8,2){
            { manaCost[1]=20;manaCost[2]=18;manaCost[3]=15; cooldown[1]=300;cooldown[2]=260;cooldown[3]=220; }
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                c.setActiveData("acid_skate_ticks",120+(l-1)*20);
                p.addEffect(new MobEffectInstance(MobEffects.SPEED,120+(l-1)*20,1,false,true));
                setCooldown(c,l); return true; }
        });

        addSubAbility(new SubAbility("supernova","Supernova","Acid eruption: 12 hearts + 4 hearts/s acid burn for 4s in 6-block radius.",10,3){
            { damage[1]=12;damage[2]=14;damage[3]=16; manaCost[1]=45;manaCost[2]=40;manaCost[3]=35; cooldown[1]=600;cooldown[2]=540;cooldown[3]=480; }
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();
                List<LivingEntity> hits=CombatUtil.getEntitiesInRadius(w,p.position(),6,p);
                for(LivingEntity e:hits){ CombatUtil.dealDamage(e,p,getScaledDamage(l)); CombatUtil.poison(e,4,1); }
                ParticleUtil.sphere(w,p.position(),6,70,ParticleUtil.dust(0.9f,0.3f,0.8f,1.5f));
                ParticleUtil.burst(w,p.position(),30,ParticleTypes.SPLASH,0.5);
                setCooldown(c,l); return true; }
        });
    }

    @Override
    public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;
        int lv=component.getQuirkLevel();
        if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();
        Vec3 look=player.getLookAngle();
        List<LivingEntity> hits=CombatUtil.getEntitiesInCone(w,player.getEyePosition(),look,10,15,player);
        for(LivingEntity e:hits){ CombatUtil.dealDamage(e,player,getScaledDamage(lv)); CombatUtil.poison(e,3,0); }
        ParticleUtil.cone(w,player.getEyePosition(),look,10,15,50,ParticleUtil.dust(0.9f,0.3f,0.8f,1.2f));
        setCooldown(component,lv);
        return true;
    }

    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        // Tick acid veil sub-ability
        for(SubAbility sa:getSubAbilities()) if(sa.getId().equals("acid_veil")) sa.tickActive(player,component,component.getSubAbilityLevel("acid_veil"));
        if(player.tickCount%20==0) ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.9f,0.3f,0.8f,0.8f),2);
    }
}
