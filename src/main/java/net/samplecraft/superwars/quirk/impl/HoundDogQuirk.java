package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class HoundDogQuirk extends Quirk {
    public HoundDogQuirk(){super("hound_dog","Hound Dog",QuirkTier.MUTATION);
    float[]d={0,5f,5.5f,6f,6.5f,7.5f,8f,8.5f,9f,9.5f,10f};float[]m={0,22f,21f,20f,19f,18f,17f,16f,15f,14f,12f};int[]c={0,300,285,270,255,240,225,210,195,180,165};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("lunge","Lunge","Leap 6 blocks, 10 hearts on landing.",4,0){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=20;manaCost[2]=18;manaCost[3]=16;cooldown[1]=240;cooldown[2]=200;cooldown[3]=160;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle().normalize().scale(1.5);p.setDeltaMovement(look.x,0.8,look.z);p.syncVelocity=true;
            c.setActiveData("lunge_ticks",15);c.setActiveData("lunge_dmg",getScaledDamage(l));
            SoundUtil.houndHowl(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("feral_bite","Feral Bite","Bite within 2 blocks: 12 hearts + Poison II for 3s.",6,1){
        {damage[1]=12;damage[2]=14;damage[3]=16;manaCost[1]=24;manaCost[2]=22;manaCost[3]=20;cooldown[1]=280;cooldown[2]=240;cooldown[3]=200;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,2);
            if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.poison(t,3,1);}
            else p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cTarget too far for Feral Bite!"));
            SoundUtil.houndHowl(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("pack_instinct","Pack Instinct","Controls nearby animals as allies for 10s.",8,2){
        {manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();
            w.getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class,p.getBoundingBox().inflate(15),a->true).forEach(a->a.addEffect(new MobEffectInstance(MobEffects.STRENGTH,200+(l-1)*20,1,false,false)));
            SoundUtil.houndHowl(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("alpha_howl","Alpha Howl","MEGA-howl: 20-block fear 10s, 10 hearts in 8-block radius.",10,3){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=50;manaCost[2]=45;manaCost[3]=40;cooldown[1]=800;cooldown[2]=720;cooldown[3]=640;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),20,p).forEach(e->{CombatUtil.applyEffect(e, MobEffects.WEAKNESS,10,1);CombatUtil.applyEffect(e, MobEffects.SLOWNESS,10,1);if(e.distanceTo(p)<8)CombatUtil.dealDamage(e,p,getScaledDamage(l));});
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),20,60,ParticleUtil.dust(0.5f,0.3f,0.1f,1.2f));
            SoundUtil.houndHowl(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();double r=10+lv*0.5;
        CombatUtil.getEntitiesInRadius(w,player.position(),r,player).forEach(e->{CombatUtil.dealDamage(e,player,getScaledDamage(lv));CombatUtil.applyEffect(e, MobEffects.WEAKNESS,5+lv/2,0);CombatUtil.applyEffect(e, MobEffects.SLOWNESS,5,0);});
        ParticleUtil.sphere(w,player.position(),r,40,ParticleUtil.dust(0.5f,0.3f,0.1f,1.2f));
        SoundUtil.houndHowl(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        Object lt=component.getActiveData("lunge_ticks");
        if(lt instanceof Integer t&&t>0){component.setActiveData("lunge_ticks",t-1);
            if(t==1){float dmg=(float)(double)component.getActiveData("lunge_dmg");CombatUtil.getEntitiesInRadius(w,player.position(),2,player).forEach(e->CombatUtil.dealDamage(e,player,dmg));ParticleUtil.burst(w,player.position(),15,ParticleUtil.dust(0.5f,0.3f,0.1f,1.2f),0.3);}}
        if(player.tickCount%15==0)ParticleUtil.playerAura(w,player,ParticleUtil.dust(0.5f,0.3f,0.1f,0.6f),2);}
    @Override public void applyPassive(ServerPlayer player,QuirkComponent component){
        // Scent tracking: Glowing on nearby entities with low health
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,Integer.MAX_VALUE,0,false,false));}
    @Override public void removePassive(ServerPlayer player,QuirkComponent component){player.removeEffect(MobEffects.NIGHT_VISION);}
}