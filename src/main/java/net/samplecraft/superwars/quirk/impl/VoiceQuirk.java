package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class VoiceQuirk extends Quirk {
    public VoiceQuirk(){super("voice","Voice",QuirkTier.EMITTER);
    float[]d={0,7f,7.7f,8.4f,9.1f,10.5f,11.4f,12.3f,13.3f,14.4f,15.6f};float[]m={0,22f,21f,20f,19f,18f,17f,16f,15f,14f,12f};int[]c={0,200,195,190,180,175,165,155,145,135,125};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("shout","Shout","Single focused scream: 10 hearts + Nausea 3s.",4,0){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=220;cooldown[2]=190;cooldown[3]=160;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,15);if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.nausea(t,3);}
            ParticleUtil.cone((ServerLevel)p.level(),p.getEyePosition(),p.getLookAngle(),15,5,20,ParticleUtil.dust(1f,0.9f,0.2f,1.5f));
            SoundUtil.voiceBlast(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("subsonic_blast","Subsonic Blast","Low-frequency: disables mob attack AI in 8-block radius for 5s.",6,1){
        {manaCost[1]=25;manaCost[2]=22;manaCost[3]=20;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),8,p).forEach(e->{CombatUtil.applyEffect(e, MobEffects.WEAKNESS,5,3);CombatUtil.applyEffect(e, MobEffects.SLOWNESS,5,1);});
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),8,50,ParticleUtil.dust(1f,0.9f,0.2f,1.2f));
            SoundUtil.voiceBlast(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("glass_cannon_shout","Glass Cannon Shout","Ultra-high frequency: 15 hearts in 5-block radius, 3 hearts self-damage.",8,2){
        {damage[1]=15;damage[2]=18;damage[3]=22;manaCost[1]=30;manaCost[2]=27;manaCost[3]=24;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),5,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
            p.setHealth(Math.max(1,p.getHealth()-6));// 3 hearts self damage
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),5,50,ParticleUtil.dust(1f,0.9f,0.2f,2f));
            SoundUtil.voiceBlast(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("one_for_the_mic","One For The Mic","20 hearts in 15-block cone + 5s echo zone.",10,3){
        {damage[1]=20;damage[2]=24;damage[3]=28;manaCost[1]=55;manaCost[2]=50;manaCost[3]=45;cooldown[1]=800;cooldown[2]=720;cooldown[3]=640;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle();
            CombatUtil.getEntitiesInCone((ServerLevel)p.level(),p.getEyePosition(),look,15,25,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
            ParticleUtil.cone((ServerLevel)p.level(),p.getEyePosition(),look,15,25,70,ParticleUtil.dust(1f,0.9f,0.2f,2f));
            c.setActiveData("mic_echo_ticks",100);c.setActiveData("mic_echo_look",look);
            SoundUtil.voiceBlast(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();Vec3 look=player.getLookAngle();double len=8+lv*0.7,width=4+lv*0.4;
        CombatUtil.getEntitiesInCone(w,player.getEyePosition(),look,len,25,player).forEach(e->{CombatUtil.dealDamage(e,player,getScaledDamage(lv));CombatUtil.knockback(e,player.position(),2);CombatUtil.nausea(e,3);});
        ParticleUtil.cone(w,player.getEyePosition(),look,len,25,50,ParticleUtil.dust(1f,0.9f,0.2f,1.5f));
        for(int r=1;r<=4;r++)ParticleUtil.ring(w,player.position(),r*2,15,ParticleUtil.dust(1f,0.9f,0.2f,1.2f),0.1);
        SoundUtil.voiceBlast(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        Object echo=component.getActiveData("mic_echo_ticks");
        if(echo instanceof Integer t&&t>0){component.setActiveData("mic_echo_ticks",t-1);
            Vec3 look=(Vec3)component.getActiveData("mic_echo_look");
            if(t%20==0&&look!=null)CombatUtil.getEntitiesInCone(w,player.getEyePosition(),look,15,25,player).forEach(e->CombatUtil.dealDamage(e,player,5));
            if(player.tickCount%5==0&&look!=null)ParticleUtil.cone(w,player.getEyePosition(),look,15,25,15,ParticleUtil.dust(1f,0.9f,0.2f,0.8f));}
        if(player.tickCount%15==0)ParticleUtil.playerAura(w,player,ParticleUtil.dust(1f,0.9f,0.2f,0.6f),2);}
}