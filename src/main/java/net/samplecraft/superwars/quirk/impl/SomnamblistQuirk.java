package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class SomnamblistQuirk extends Quirk {
    public SomnamblistQuirk(){super("somnambulist","Somnambulist",QuirkTier.EMITTER);
    for(int i=1;i<=10;i++){manaCostByLevel[i]=25f-i;cooldownByLevel[i]=400-i*20;}
    addSubAbility(new SubAbility("sleep_dart","Sleep Dart","Concentrated mist: single target asleep 6s.",4,0){
        {manaCost[1]=20;manaCost[2]=18;manaCost[3]=15;cooldown[1]=260;cooldown[2]=220;cooldown[3]=180;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,12);
            if(t!=null){CombatUtil.root(t,CombatUtil.scaleCC(6,t instanceof ServerPlayer));CombatUtil.applyEffect(t, MobEffects.SLOWNESS,CombatUtil.scaleCC(6,t instanceof ServerPlayer),5);CombatUtil.blind(t,CombatUtil.scaleCC(3,t instanceof ServerPlayer));
                ParticleUtil.beam((ServerLevel)p.level(),p.getEyePosition(),t.position().add(0,1,0),0.3,ParticleUtil.dust(0.6f,0.3f,0.8f,1.2f));}
            SoundUtil.sleepGas(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("dream_barrier","Dream Barrier","Mist cloud around self: melee attackers slowed III for 3s.",6,1){
        {manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("dream_barrier_ticks",120+(l-1)*10);
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),3,20,ParticleUtil.dust(0.6f,0.3f,0.8f,1.2f));
            SoundUtil.sleepGas(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("nightmare","Nightmare","Sleeping targets take 2 hearts during their sleep.",8,2){
        {manaCost[1]=0;cooldown[1]=20;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){c.setActiveData("nightmare_passive",true);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aNightmare: passive activated!"));return true;}});
    addSubAbility(new SubAbility("eternal_sleep","Eternal Sleep","25-block cloud: permanent sleep until hit.",10,3){
        {manaCost[1]=60;manaCost[2]=54;manaCost[3]=48;cooldown[1]=800;cooldown[2]=720;cooldown[3]=640;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("eternal_sleep_ticks",200+(l-1)*20);
            SoundUtil.sleepGas(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        double r=6+lv*0.6;component.setActiveData("mist_ticks",120+lv*10);component.setActiveData("mist_radius",r);
        ParticleUtil.sphere((ServerLevel)player.level(),player.position(),r,50,ParticleUtil.dust(0.6f,0.3f,0.8f,1.2f));
        SoundUtil.sleepGas(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        // Active mist cloud
        Object mt=component.getActiveData("mist_ticks");
        if(mt instanceof Integer t&&t>0){component.setActiveData("mist_ticks",t-1);
            if(t%20==0){double r=(double)component.getActiveData("mist_radius");
                CombatUtil.getEntitiesInRadius(w,player.position(),r,player).forEach(e->{
                    CombatUtil.applyEffect(e, MobEffects.SLOWNESS,3,2);CombatUtil.applyEffect(e, MobEffects.WEAKNESS,3,1);
                    boolean nightmare=component.getActiveData("nightmare_passive") instanceof Boolean b&&b;
                    if(nightmare)CombatUtil.dealDamage(e,player,2);});}
            if(player.tickCount%5==0){double r=(double)component.getActiveData("mist_radius");ParticleUtil.ring(w,player.position(),r/2,15,ParticleUtil.dust(0.6f,0.3f,0.8f,0.8f),1);}}
        // Dream barrier
        Object dbt=component.getActiveData("dream_barrier_ticks");
        if(dbt instanceof Integer t&&t>0){component.setActiveData("dream_barrier_ticks",t-1);
            if(player.tickCount%5==0){CombatUtil.getEntitiesInRadius(w,player.position(),3,player).forEach(e->CombatUtil.applyEffect(e, MobEffects.SLOWNESS,3,2));ParticleUtil.playerAura(w,player,ParticleUtil.dust(0.6f,0.3f,0.8f,0.8f),3);}}
        // Eternal sleep cloud
        Object est=component.getActiveData("eternal_sleep_ticks");
        if(est instanceof Integer t&&t>0){component.setActiveData("eternal_sleep_ticks",t-1);
            if(t%20==0)CombatUtil.getEntitiesInRadius(w,player.position(),25,player).forEach(e->{CombatUtil.root(e,5);CombatUtil.applyEffect(e, MobEffects.SLOWNESS,5,5);CombatUtil.blind(e,5);});
            if(player.tickCount%4==0)ParticleUtil.sphere(w,player.position(),15,20,ParticleUtil.dust(0.6f,0.3f,0.8f,0.6f));}
        if(player.tickCount%20==0)ParticleUtil.playerAura(w,player,ParticleUtil.dust(0.6f,0.3f,0.8f,0.6f),2);}
}