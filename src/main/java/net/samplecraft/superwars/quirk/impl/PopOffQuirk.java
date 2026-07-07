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
import net.samplecraft.superwars.util.SoundUtil;
import java.util.List;

/** Quirk: Pop Off (Minoru Mineta) */
public class PopOffQuirk extends Quirk {
    private static final float[]DMG={0,1f,1.2f,1.4f,1.6f,2f,2.2f,2.4f,2.6f,2.8f,3f};
    private static final float[]MANA={0,12f,11f,10f,9f,8f,7f,6f,5f,4f,3f};
    private static final int[]CD={0,80,75,70,65,60,55,50,45,40,35};

    public PopOffQuirk(){
        super("pop_off","Pop Off",QuirkTier.EMITTER);
        for(int i=1;i<=10;i++){damageByLevel[i]=DMG[i];manaCostByLevel[i]=MANA[i];cooldownByLevel[i]=CD[i];}

        addSubAbility(new SubAbility("ball_cluster","Ball Cluster","5 balls in a fan: independent sticking.",4,0){
            {damage[1]=1;damage[2]=1.5f;damage[3]=2;manaCost[1]=20;manaCost[2]=18;manaCost[3]=16;cooldown[1]=200;cooldown[2]=170;cooldown[3]=140;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
                for(int i=-2;i<=2;i++){double spread=i*0.2;
                    Vec3 dir=new Vec3(look.x+spread,look.y,look.z+spread).normalize();
                    Vec3 end=p.getEyePosition().add(dir.scale(12));
                    CombatUtil.getEntitiesInRadius(w,end,1,p).forEach(e->{CombatUtil.root(e,CombatUtil.scaleCC(5,e instanceof ServerPlayer));CombatUtil.dealDamage(e,p,getScaledDamage(l));});
                    ParticleUtil.burst(w,end,8,ParticleUtil.dust(0.5f,0.2f,0.6f,1.2f),0.2);}
                SoundUtil.popOffThrow(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("grape_rush","Grape Rush","Bounce along walls at speed: 3 hearts per entity touched for 3s.",6,1){
            {damage[1]=3;damage[2]=4;damage[3]=5;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                p.addEffect(new MobEffectInstance(MobEffects.SPEED,60,2,false,true));
                c.setActiveData("grape_rush_ticks",60);c.setActiveData("grape_rush_dmg",getScaledDamage(l));
                SoundUtil.popOffThrow(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("barrier_balls","Barrier Balls","8 balls as sticky wall — slows entities that pass.",8,2){
            {manaCost[1]=25;manaCost[2]=22;manaCost[3]=20;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();Vec3 front=p.position().add(look.scale(3));
                c.setActiveData("barrier_ticks",160);c.setActiveData("barrier_pos",front);
                for(int i=0;i<8;i++){double a=Math.PI/4*i;
                    Vec3 bp=front.add(new Vec3(Math.cos(a)*1.5,i/4*0.8,Math.sin(a)*1.5));
                    ParticleUtil.burst(w,bp,5,ParticleUtil.dust(0.5f,0.2f,0.6f,1.5f),0.1);}
                SoundUtil.popOffStick(w,front);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("pop_bomb","Pop Bomb","Charged ball: sticks and detonates after 2s for 10 hearts.",10,3){
            {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=35;manaCost[2]=32;manaCost[3]=28;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                LivingEntity t=CombatUtil.getLookedAtEntity(p,12);Vec3 pos=t!=null?t.position():p.getEyePosition().add(p.getLookAngle().scale(12));
                c.setActiveData("pop_bomb_ticks",40);c.setActiveData("pop_bomb_pos",pos);c.setActiveData("pop_bomb_dmg",getScaledDamage(l));
                ParticleUtil.burst((ServerLevel)p.level(),pos.add(0, 1, 0),10,ParticleUtil.dust(0.5f,0.2f,0.6f,1.5f),0.2);
                SoundUtil.popOffThrow(p);setCooldown(c,l);return true;}
        });
    }

    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;
        int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();
        LivingEntity t=CombatUtil.getLookedAtEntity(player,12+lv*0.8);
        if(t!=null){CombatUtil.root(t,CombatUtil.scaleCC(5+lv/2,t instanceof ServerPlayer));CombatUtil.dealDamage(t,player,getScaledDamage(lv));
            ParticleUtil.sphere(w,t.position().add(0,1,0),0.8,12,ParticleUtil.dust(0.5f,0.2f,0.6f,1.2f));}
        ParticleUtil.playerAura(w,player,ParticleUtil.dust(0.5f,0.2f,0.6f,0.8f),5);
        SoundUtil.popOffThrow(player);setCooldown(component,lv);return true;
    }

    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        // Grape rush collision
        Object grt=component.getActiveData("grape_rush_ticks");
        if(grt instanceof Integer t&&t>0){component.setActiveData("grape_rush_ticks",t-1);
            float dmg=(float)(double)component.getActiveData("grape_rush_dmg");
            CombatUtil.getEntitiesInRadius(w,player.position(),1.5,player).forEach(e->CombatUtil.dealDamage(e,player,dmg/20f));}
        // Pop bomb countdown
        Object pbt=component.getActiveData("pop_bomb_ticks");
        if(pbt instanceof Integer t&&t>0){component.setActiveData("pop_bomb_ticks",t-1);
            if(t==1){Vec3 pos=(Vec3)component.getActiveData("pop_bomb_pos");float dmg=(float)(double)component.getActiveData("pop_bomb_dmg");
                CombatUtil.getEntitiesInRadius(w,pos,3,player).forEach(e->CombatUtil.dealDamage(e,player,dmg));
                ParticleUtil.burst(w,pos.add(0, 1, 0),30,ParticleUtil.dust(0.5f,0.2f,0.6f,1.5f),0.5);
                SoundUtil.popOffStick(w,pos);component.clearActiveData("pop_bomb_ticks");}}
        // Barrier
        Object bt=component.getActiveData("barrier_ticks");
        if(bt instanceof Integer t&&t>0){component.setActiveData("barrier_ticks",t-1);
            Vec3 pos=(Vec3)component.getActiveData("barrier_pos");
            if(player.tickCount%5==0&&pos!=null){
                CombatUtil.getEntitiesInRadius(w,pos,2,player).forEach(e->CombatUtil.applyEffect(e, MobEffects.SLOWNESS,2,2));
                ParticleUtil.ring(w,pos,1.5,8,ParticleUtil.dust(0.5f,0.2f,0.6f,0.8f),1);}}
    }

    @Override public void applyPassive(ServerPlayer player,QuirkComponent component){
        // Wall cling handled in PlayerEntityMixin
    }
}
