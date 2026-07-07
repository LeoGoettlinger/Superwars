package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class PoltergeistQuirk extends Quirk {
    public PoltergeistQuirk(){super("poltergeist","Poltergeist",QuirkTier.EMITTER);
    float[]d={0,4f,4.4f,4.8f,5.2f,6f,6.5f,7f,7.5f,8f,9f};float[]m={0,20f,19f,18f,17f,16f,15f,14f,13f,12f,10f};int[]c={0,160,155,150,145,140,130,120,110,105,100};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("ghost_grip","Ghost Grip","Suspend one entity in midair for 4s.",4,0){
        {manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=260;cooldown[2]=220;cooldown[3]=180;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,10);
            if(t!=null){t.addEffect(new MobEffectInstance(MobEffects.LEVITATION,80+(l-1)*10,1,false,true));
                ParticleUtil.sphere((ServerLevel)p.level(),t.position().add(0,1,0),1,15,ParticleUtil.dust(0.6f,0.4f,0.8f,1.2f));}
            SoundUtil.telekinesisSweep(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("poltergeist_barrier","Poltergeist Barrier","Levitated blocks shield: absorbs 3 attacks.",6,1){
        {manaCost[1]=25;manaCost[2]=22;manaCost[3]=20;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("polter_shields",3);
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,200,1,false,true));
            ParticleUtil.sphere((ServerLevel)p.level(),p.position().add(0,1,0),2,20,ParticleUtil.dust(0.6f,0.4f,0.8f,1.5f));
            SoundUtil.telekinesisSweep(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("crush","Crush","Psychic crush: 10 hearts on levitated target.",8,2){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,12);
            if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.knockback(t,p.position(),2);}
            ParticleUtil.burst((ServerLevel)p.level(),t!=null?t.position().add(0,1,0):p.position(),20,ParticleUtil.dust(0.6f,0.4f,0.8f,1.5f),0.4);
            SoundUtil.telekinesisSweep(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("telekinetic_storm","Telekinetic Storm","Throws all entities in 10-block radius outward: 6 hearts each.",10,3){
        {damage[1]=6;damage[2]=8;damage[3]=10;manaCost[1]=45;manaCost[2]=40;manaCost[3]=35;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),10,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.knockback(e,p.position(),3);});
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),10,70,ParticleUtil.dust(0.6f,0.4f,0.8f,1.5f));
            SoundUtil.telekinesisSweep(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();
        CombatUtil.getEntitiesInRadius(w,player.position(),5+lv*0.3,player).stream().limit(3+lv/3).forEach(e->{
            CombatUtil.dealDamage(e,player,getScaledDamage(lv));CombatUtil.knockback(e,player.position(),1.5);
            ParticleUtil.sphere(w,e.position().add(0,1,0),0.5,8,ParticleUtil.dust(0.6f,0.4f,0.8f,1.2f));});
        SoundUtil.telekinesisSweep(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){if(player.tickCount%15==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.6f,0.4f,0.8f,0.8f),2);}
}