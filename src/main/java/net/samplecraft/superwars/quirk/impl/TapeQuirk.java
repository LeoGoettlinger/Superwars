package net.samplecraft.superwars.quirk.impl;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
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

/** Quirk: Tape (Hanta Sero) */
public class TapeQuirk extends Quirk {
    private static final float[]DMG={0,2f,2.5f,3f,3.5f,4f,4.5f,5f,5.5f,6f,7f};
    private static final float[]MANA={0,15f,14f,13f,12f,11f,10f,9f,8f,7f,6f};
    private static final int[]CD={0,100,95,90,85,80,75,70,65,60,55};

    public TapeQuirk(){
        super("tape","Tape",QuirkTier.EMITTER);
        for(int i=1;i<=10;i++){damageByLevel[i]=DMG[i];manaCostByLevel[i]=MANA[i];cooldownByLevel[i]=CD[i];}

        addSubAbility(new SubAbility("tape_cage","Tape Cage","Fully encase one entity in tape for 6s.",4,0){
            {damage[1]=1;damage[2]=1.5f;damage[3]=2;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=240;cooldown[2]=200;cooldown[3]=160;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                LivingEntity t=CombatUtil.getLookedAtEntity(p,10);
                if(t!=null){CombatUtil.root(t,CombatUtil.scaleCC(6,t instanceof ServerPlayer));CombatUtil.dealDamage(t,p,getScaledDamage(l));
                    ParticleUtil.sphere((ServerLevel)p.level(),t.position().add(0,1,0),1,20,ParticleUtil.dust(0.9f,0.9f,0.9f,1.2f));}
                SoundUtil.tapeHit((ServerLevel)p.level(),p.position());setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("swing_shot","Swing Shot","Tape to high block, swing through enemies: 6 hearts.",6,1){
            {damage[1]=6;damage[2]=8;damage[3]=10;manaCost[1]=20;manaCost[2]=18;manaCost[3]=16;cooldown[1]=200;cooldown[2]=170;cooldown[3]=140;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                Vec3 look=p.getLookAngle();
                p.setDeltaMovement(look.scale(1.5).add(0,0.5,0));p.syncVelocity=true;
                c.setActiveData("swing_ticks",12);c.setActiveData("swing_dmg",getScaledDamage(l));
                ParticleUtil.beam((ServerLevel)p.level(),p.position().add(0,1,0),p.position().add(0,6,0).add(look.scale(5)),0.5,ParticleUtil.dust(0.9f,0.9f,0.9f,1.2f));
                SoundUtil.tapeShoot(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("tape_net","Tape Net","Net expansion: catches all in 5-block radius for 4s.",8,2){
            {damage[1]=2;damage[2]=3;damage[3]=4;manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
                Vec3 center=p.getEyePosition().add(look.scale(8));
                CombatUtil.getEntitiesInRadius(w,center,5,p).forEach(e->{CombatUtil.root(e,CombatUtil.scaleCC(4,e instanceof ServerPlayer));CombatUtil.dealDamage(e,p,getScaledDamage(l));});
                for(int r=1;r<=3;r++)ParticleUtil.ring(w,center,r*1.5,15,ParticleUtil.dust(0.9f,0.9f,0.9f,1.2f),0.5);
                SoundUtil.tapeShoot(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("tape_tornado","Tape Tornado","Spinning cocoon in 3-block radius: 5 hearts/s for 4s.",10,3){
            {damage[1]=5;damage[2]=6;damage[3]=7;manaCost[1]=35;manaCost[2]=32;manaCost[3]=28;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                c.setActiveData("tape_tornado_ticks",80);c.setActiveData("tape_tornado_dmg",getScaledDamage(l));
                SoundUtil.tapeShoot(p);setCooldown(c,l);return true;}
        });
    }

    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;
        int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();
        Vec3 look=player.getLookAngle();
        double range=15+lv*1;
        LivingEntity target=CombatUtil.getLookedAtEntity(player,range);
        if(target!=null){
            CombatUtil.dealDamage(target,player,getScaledDamage(lv));
            CombatUtil.root(target,CombatUtil.scaleCC(4+lv/2,target instanceof ServerPlayer));
            ParticleUtil.beam(w,player.getEyePosition(),target.position().add(0,1,0),0.3,ParticleUtil.dust(0.9f,0.9f,0.9f,1.2f));
            SoundUtil.tapeHit(w,target.position());
        }else{
            // Grapple to block
            Vec3 tp=player.getEyePosition().add(look.scale(range));
            Vec3 dir=tp.subtract(player.position()).normalize().scale(1.3);
            player.setDeltaMovement(dir);player.syncVelocity=true;
            ParticleUtil.beam(w,player.getEyePosition(),tp,0.3,ParticleUtil.dust(0.9f,0.9f,0.9f,1.2f));
        }
        SoundUtil.tapeShoot(player);setCooldown(component,lv);return true;
    }

    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        // Swing collision
        Object st=component.getActiveData("swing_ticks");
        if(st instanceof Integer t&&t>0){component.setActiveData("swing_ticks",t-1);
            float dmg=(float)(double)component.getActiveData("swing_dmg");
            CombatUtil.getEntitiesInRadius(w,player.position(),1.5,player).forEach(e->CombatUtil.dealDamage(e,player,dmg/12f));}
        // Tape tornado
        Object tt=component.getActiveData("tape_tornado_ticks");
        if(tt instanceof Integer t&&t>0){component.setActiveData("tape_tornado_ticks",t-1);
            if(t%20==0){float dmg=(float)(double)component.getActiveData("tape_tornado_dmg");
                CombatUtil.getEntitiesInRadius(w,player.position(),3,player).forEach(e->CombatUtil.dealDamage(e,player,dmg));}
            if(player.tickCount%3==0)ParticleUtil.ring(w,player.position(),3,12,ParticleUtil.dust(0.9f,0.9f,0.9f,1f),1);}
    }
}
