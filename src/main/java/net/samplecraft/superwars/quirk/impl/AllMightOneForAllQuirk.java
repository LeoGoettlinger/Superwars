package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class AllMightOneForAllQuirk extends Quirk {
    public AllMightOneForAllQuirk(){super("all_might_ofa","One For All (All Might)",QuirkTier.ACCUMULATION);
    float[]d={0,15f,16.5f,18f,19.5f,22.5f,24.3f,26.2f,28.4f,30.6f,33f};float[]m={0,40f,38f,36f,34f,31f,28f,25f,22f,19f,16f};int[]c={0,160,155,150,145,140,130,120,110,105,100};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("detroit_smash","Detroit Smash","Downward smash: 18 hearts, 6-block radius, craters ground.",4,0){
        {damage[1]=18;damage[2]=21;damage[3]=24;manaCost[1]=35;manaCost[2]=31;manaCost[3]=27;cooldown[1]=260;cooldown[2]=230;cooldown[3]=200;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();
            CombatUtil.getEntitiesInRadius(w,p.position(),6,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.launchUp(e,1.5);});
            for(int r=1;r<=4;r++)ParticleUtil.ring(w,p.position(),r*1.5,20,ParticleTypes.CLOUD,0.1);
            SoundUtil.allMightSmash(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("carolina_smash","Carolina Smash","Dual rapid karate-chop: 10 hearts each = 20 total.",6,1){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=35;manaCost[2]=31;manaCost[3]=27;cooldown[1]=280;cooldown[2]=250;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle();float dmg=getScaledDamage(l);
            CombatUtil.getEntitiesInCone((ServerLevel)p.level(),p.getEyePosition(),look,5,20,p).forEach(e->CombatUtil.dealDamage(e,p,dmg));
            ParticleUtil.cone((ServerLevel)p.level(),p.getEyePosition(),look,5,20,30,ParticleTypes.CLOUD);
            SoundUtil.allMightSmash(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("oklahoma_smash","Oklahoma Smash","Spinning overhead smash: 16 hearts, 5-block radius, 6-block launch.",8,2){
        {damage[1]=16;damage[2]=19;damage[3]=22;manaCost[1]=38;manaCost[2]=34;manaCost[3]=30;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();
            CombatUtil.getEntitiesInRadius(w,p.position(),5,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.knockback(e,p.position(),3);CombatUtil.launchUp(e,1);});
            ParticleUtil.sphere(w,p.position().add(0,1,0),5,60,ParticleTypes.CLOUD);
            SoundUtil.allMightSmash(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("united_states_smash","United States of Smash","ULTIMATE: 30 hearts + 15 hearts in 8-block radius.",10,3){
        {damage[1]=30;damage[2]=35;damage[3]=40;manaCost[1]=70;manaCost[2]=63;manaCost[3]=56;cooldown[1]=1200;cooldown[2]=1080;cooldown[3]=960;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
            CombatUtil.getLookedAtEntity(p,8);
            var primary=CombatUtil.getLookedAtEntity(p,8);if(primary!=null)CombatUtil.dealDamage(primary,p,getScaledDamage(l));
            CombatUtil.getEntitiesInRadius(w,p.position(),8,p).forEach(e->{CombatUtil.dealDamage(e,p,15);CombatUtil.knockback(e,p.position(),4);});
            for(int r=1;r<=6;r++)ParticleUtil.ring(w,p.position(),r*2,25,ParticleTypes.CLOUD,0.2);
            SoundUtil.allMightSmash(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();Vec3 look=player.getLookAngle();
        CombatUtil.getEntitiesInCone(w,player.getEyePosition(),look,8+lv*0.5,20,player).forEach(e->{CombatUtil.dealDamage(e,player,getScaledDamage(lv));CombatUtil.knockback(e,player.position(),2.5);});
        for(int r=1;r<=3;r++)ParticleUtil.ring(w,player.position(),r*2,20,ParticleTypes.CLOUD,0.1);
        ParticleUtil.playerAura(w,player,ParticleTypes.CLOUD,25);
        SoundUtil.allMightSmash(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        if(player.tickCount%10==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleTypes.CLOUD,3);}
    @Override public void applyPassive(ServerPlayer player,QuirkComponent component){
        // Intimidation aura: nearby mobs get weakness passive handled in tick
    }
}