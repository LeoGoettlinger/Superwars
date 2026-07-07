package net.samplecraft.superwars.quirk.impl;

import net.minecraft.world.entity.LivingEntity;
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
import net.samplecraft.superwars.util.SoundUtil;

import java.util.List;

/** Quirk: Naval Laser (Yuga Aoyama) — continuous navel laser beam */
public class NavalLaserQuirk extends Quirk {

    private static final float[] DPS    = {0,3f,3.3f,3.6f,3.9f,4.5f,5f,5.4f,5.8f,6.2f,7f};
    private static final float[] MANA   = {0,25f,24f,23f,22f,20f,18f,16f,14f,12f,10f};
    private static final int[]   CD     = {0,240,230,220,210,200,190,180,170,160,150};

    public NavalLaserQuirk() {
        super("naval_laser","Naval Laser",QuirkTier.EMITTER);
        for(int i=1;i<=10;i++){damageByLevel[i]=DPS[i];manaCostByLevel[i]=MANA[i];cooldownByLevel[i]=CD[i];}

        addSubAbility(new SubAbility("crescent_beam","Crescent Beam","Sweep laser in 180° arc: 5 hearts.",4,0){
            {damage[1]=5;damage[2]=7;damage[3]=9;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=220;cooldown[2]=190;cooldown[3]=160;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();
                Vec3 look=p.getLookAngle();look=new Vec3(look.x,0,look.z).normalize();
                CombatUtil.getEntitiesInCone(w,p.getEyePosition(),look,12,90,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
                ParticleUtil.cone(w,p.getEyePosition(),look,12,90,50,ParticleUtil.dust(1f,1f,0.3f,1.5f));
                SoundUtil.navalLaserFire(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("cant_stop_twinkling","Can't Stop Twinkling","Three rapid laser pulses: 6 hearts each.",6,1){
            {damage[1]=6;damage[2]=8;damage[3]=10;manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=260;cooldown[2]=230;cooldown[3]=200;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
                for(int i=0;i<3;i++){
                    double spread=(i-1)*0.15;
                    Vec3 dir=new Vec3(look.x+spread,look.y,look.z).normalize();
                    Vec3 end=p.getEyePosition().add(dir.scale(20));
                    CombatUtil.getEntitiesInRadius(w,end,1.5,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
                    ParticleUtil.beam(w,p.getEyePosition(),end,0.4,ParticleUtil.dust(1f,1f,0.3f,1.5f));
                }
                SoundUtil.navalLaserFire(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("twinkling_barrier","Twinkling Barrier","Sparkle burst — deflects one projectile (passive, 12s recharge).",8,2){
            {manaCost[1]=20;manaCost[2]=18;manaCost[3]=15;cooldown[1]=240;cooldown[2]=210;cooldown[3]=180;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                c.setActiveData("laser_barrier",true);
                ParticleUtil.sphere((ServerLevel)p.level(),p.position().add(0,1,0),2,30,ParticleUtil.dust(1f,1f,0.3f,1.2f));
                SoundUtil.navalLaserFire(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("la_brava_laser","La Brava Laser","ULTIMATE: 25 hearts, pierces 3 blocks, 30-block range.",10,3){
            {damage[1]=25;damage[2]=28;damage[3]=32;manaCost[1]=55;manaCost[2]=50;manaCost[3]=45;cooldown[1]=800;cooldown[2]=720;cooldown[3]=640;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
                List<LivingEntity> hits=CombatUtil.getEntitiesInCone(w,p.getEyePosition(),look,30,5,p);
                hits.forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
                ParticleUtil.beam(w,p.getEyePosition(),p.getEyePosition().add(look.scale(30)),0.3,ParticleUtil.dust(1f,1f,0.1f,2f));
                for(int i=0;i<5;i++)ParticleUtil.ring(w,p.getEyePosition().add(look.scale(i*6)),1,15,ParticleUtil.dust(1f,0.8f,0f,1.5f),0);
                SoundUtil.navalLaserFire(p);setCooldown(c,l);return true;}
        });
    }

    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;
        int lv=component.getQuirkLevel();
        ManaComponent mana=ManaComponent.get(player);
        // Held duration: up to 2s = 40 ticks, max 4s=80 at lv10; costs per tick
        int maxHold=40+lv*4;
        int actualHeld=Math.min(held,maxHold);
        float totalCost=MANA[lv]*(actualHeld/20f);
        if(mana==null||!mana.consume(totalCost)){sendNoManaMessage(player);return false;}
        ServerLevel w=(ServerLevel)player.level();
        Vec3 look=player.getLookAngle();
        double range=15+lv*1.5;
        // Beam damage per second of hold
        float totalDmg=DPS[lv]*(actualHeld/20f)*net.samplecraft.superwars.config.SuperwarsConfig.get().quirkDamageMultiplier;
        CombatUtil.getEntitiesInCone(w,player.getEyePosition(),look,range,5,player).forEach(e->CombatUtil.dealDamage(e,player,totalDmg));
        // Nausea if overcharged (>2s)
        if(held>40&&lv<10)CombatUtil.nausea(player,3);
        // Laser visual
        ParticleUtil.beam(w,player.getEyePosition(),player.getEyePosition().add(look.scale(range)),0.3,ParticleUtil.dust(1f,1f,0.3f,1.5f));
        ParticleUtil.playerAura(w,player,ParticleUtil.dust(1f,1f,0.2f,1.2f),8);
        SoundUtil.navalLaserFire(player);
        setCooldown(component,lv);return true;
    }
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        if(player.tickCount%15==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(1f,0.9f,0.2f,0.8f),2);
    }
}
