package net.samplecraft.superwars.quirk.impl;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.resources.Identifier;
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
import net.samplecraft.superwars.util.SoundUtil;
import java.util.UUID;

/** Quirk: Tail (Mashirao Ojiro) */
public class TailQuirk extends Quirk {
    private static final float[]DMG={0,6f,6.6f,7.2f,7.8f,9f,9.7f,10.5f,11.4f,12.3f,13.3f};
    private static final float[]MANA={0,15f,14f,13f,12f,11f,10f,9f,8f,7f,6f};
    private static final int[]CD={0,120,115,110,105,100,95,90,85,80,75};
    private static final Identifier MELEE_MODIFIER=Identifier.fromNamespaceAndPath("superwars","tail_melee");

    public TailQuirk(){
        super("tail","Tail",QuirkTier.MUTATION);
        for(int i=1;i<=10;i++){damageByLevel[i]=DMG[i];manaCostByLevel[i]=MANA[i];cooldownByLevel[i]=CD[i];}

        addSubAbility(new SubAbility("tail_whip","Tail Whip","Precision strike: 9 hearts + 3s Slowness.",4,0){
            {damage[1]=9;damage[2]=11;damage[3]=13;manaCost[1]=18;manaCost[2]=16;manaCost[3]=14;cooldown[1]=180;cooldown[2]=150;cooldown[3]=120;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                LivingEntity t=CombatUtil.getLookedAtEntity(p,5);
                if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.applyEffect(t, MobEffects.SLOWNESS,CombatUtil.scaleCC(3,t instanceof ServerPlayer),1);}
                SoundUtil.tailSpin(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("tornado_tail","Tornado Tail","Tail helicopter hover: 6 hearts/s for 3s below.",6,1){
            {damage[1]=6;damage[2]=7;damage[3]=8;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,60,0,false,true));
                c.setActiveData("tornado_ticks",60);c.setActiveData("tornado_dmg",getScaledDamage(l));
                SoundUtil.tailSpin(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("ground_slam","Ground Slam","Tail slam: 12 hearts, 2-block crater in soft ground.",8,2){
            {damage[1]=12;damage[2]=14;damage[3]=16;manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=280;cooldown[2]=250;cooldown[3]=220;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();
                CombatUtil.getEntitiesInRadius(w,p.position(),4,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
                ParticleUtil.shockwave(w,p.position(),4,3,ParticleUtil.dust(0.6f,0.5f,0.4f,1.5f));
                SoundUtil.bigFistSmash(w,p.position());setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("infinite_spin","Infinite Spin","5s: immune to knockback, 8 hearts to all that touch.",10,3){
            {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=40;manaCost[2]=36;manaCost[3]=32;cooldown[1]=500;cooldown[2]=450;cooldown[3]=400;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                c.setActiveData("inf_spin_ticks",100);c.setActiveData("inf_spin_dmg",getScaledDamage(l));
                p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,100,1,false,true));
                SoundUtil.tailSpin(p);setCooldown(c,l);return true;}
        });
    }

    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;
        int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();
        CombatUtil.getEntitiesInRadius(w,player.position(),3+lv*0.2,player).forEach(e->{
            CombatUtil.dealDamage(e,player,getScaledDamage(lv));CombatUtil.knockback(e,player.position(),1.5);});
        ParticleUtil.sphere(w,player.position(),3+lv*0.2,30,ParticleUtil.dust(0.6f,0.5f,0.4f,1.2f));
        SoundUtil.tailSpin(player);setCooldown(component,lv);return true;
    }

    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        // Tornado tick
        Object tt=component.getActiveData("tornado_ticks");
        if(tt instanceof Integer t&&t>0){
            component.setActiveData("tornado_ticks",t-1);
            if(t%20==0){float dmg=(float)(double)component.getActiveData("tornado_dmg");
                CombatUtil.getEntitiesInRadius((ServerLevel)player.level(),player.position().subtract(0,1,0),2,player).forEach(e->CombatUtil.dealDamage(e,player,dmg));}
            if(player.tickCount%4==0)ParticleUtil.ring((ServerLevel)player.level(),player.position(),1.5,10,ParticleUtil.dust(0.6f,0.5f,0.4f,1f),0);
        }
        // Infinite spin tick
        Object ist=component.getActiveData("inf_spin_ticks");
        if(ist instanceof Integer t&&t>0){
            component.setActiveData("inf_spin_ticks",t-1);
            float dmg=(float)(double)component.getActiveData("inf_spin_dmg");
            CombatUtil.getEntitiesInRadius((ServerLevel)player.level(),player.position(),2,player).forEach(e->CombatUtil.dealDamage(e,player,dmg/20f));
            if(player.tickCount%3==0)ParticleUtil.ring((ServerLevel)player.level(),player.position(),2,12,ParticleUtil.dust(0.6f,0.5f,0.4f,1.2f),1);
        }
    }

    @Override public void applyPassive(ServerPlayer player,QuirkComponent component){
        var attr=player.getAttribute(Attributes.ATTACK_DAMAGE);
        if(attr!=null){attr.removeModifier(MELEE_MODIFIER);
            attr.addOrUpdateTransientModifier(new AttributeModifier(MELEE_MODIFIER,0.05,AttributeModifier.Operation.ADD_MULTIPLIED_BASE));}
    }
    @Override public void removePassive(ServerPlayer player,QuirkComponent component){
        var attr=player.getAttribute(Attributes.ATTACK_DAMAGE);
        if(attr!=null)attr.removeModifier(MELEE_MODIFIER);
    }
}
