package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;
public class GyrateQuirk extends Quirk {
    public GyrateQuirk(){super("gyrate","Gyrate",QuirkTier.MUTATION);
    float[]d={0,10f,11f,12f,13f,15f,16f,17f,18.5f,20f,22f};float[]m={0,18f,17f,16f,15f,14f,13f,12f,11f,10f,8f};int[]c={0,160,155,150,145,140,130,120,110,105,100};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("drill_charge","Drill Charge","Rotating arm dash 5 blocks: 12 hearts to first entity.",4,0){
        {damage[1]=12;damage[2]=14;damage[3]=16;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=240;cooldown[2]=200;cooldown[3]=160;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle().scale(1.5);p.setDeltaMovement(look);p.syncVelocity=true;
            c.setActiveData("drill_ticks",8);c.setActiveData("drill_dmg",getScaledDamage(l));
            SoundUtil.gyrate(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("gyro_deflect","Gyro Deflect","Rotating arm deflects next projectile back at sender.",6,1){
        {manaCost[1]=20;manaCost[2]=18;manaCost[3]=15;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("deflect_ready",true);
            ParticleUtil.ring((ServerLevel)p.level(),p.position().add(0,1,0),1.5,15,ParticleUtil.dust(0.8f,0.5f,0.2f,1.5f),0);
            SoundUtil.gyrate(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("centrifugal_slam","Centrifugal Slam","Full-body 3s rotation: 5 hearts/s in 2.5-block radius.",8,2){
        {damage[1]=5;damage[2]=6;damage[3]=7;manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("centri_ticks",60);c.setActiveData("centri_dmg",getScaledDamage(l));
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,60,1,false,true));
            SoundUtil.gyrate(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("tornado_form","Tornado Form","6s vortex: immune to knockback, 8 hearts/s in range.",10,3){
        {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=45;manaCost[2]=40;manaCost[3]=35;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("tornado_ticks",120);c.setActiveData("tornado_dmg",getScaledDamage(l));
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,120,3,false,true));
            SoundUtil.gyrate(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        component.setActiveData("gyrate_window_ticks",160+(lv*8));
        ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.8f,0.5f,0.2f,1.5f),20);
        SoundUtil.gyrate(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        Object gwt=component.getActiveData("gyrate_window_ticks");
        if(gwt instanceof Integer t&&t>0){component.setActiveData("gyrate_window_ticks",t-1);if(player.tickCount%4==0)ParticleUtil.ring(w,player.position(),1,8,ParticleUtil.dust(0.8f,0.5f,0.2f,1f),0.5);}
        // Drill dash
        Object dt=component.getActiveData("drill_ticks");
        if(dt instanceof Integer t&&t>0){component.setActiveData("drill_ticks",t-1);float dmg=(float)(double)component.getActiveData("drill_dmg");
            CombatUtil.getEntitiesInRadius(w,player.position(),1.5,player).stream().findFirst().ifPresent(e->{CombatUtil.dealDamage(e,player,dmg);component.setActiveData("drill_ticks",0);});}
        // Centrifugal
        Object ct=component.getActiveData("centri_ticks");
        if(ct instanceof Integer t&&t>0){component.setActiveData("centri_ticks",t-1);
            if(t%20==0){float dmg=(float)(double)component.getActiveData("centri_dmg");CombatUtil.getEntitiesInRadius(w,player.position(),2.5,player).forEach(e->CombatUtil.dealDamage(e,player,dmg));}
            if(player.tickCount%3==0)ParticleUtil.ring(w,player.position(),2.5,10,ParticleUtil.dust(0.8f,0.5f,0.2f,1f),0.5);}
        // Tornado
        Object tt=component.getActiveData("tornado_ticks");
        if(tt instanceof Integer t&&t>0){component.setActiveData("tornado_ticks",t-1);
            if(t%20==0){float dmg=(float)(double)component.getActiveData("tornado_dmg");CombatUtil.getEntitiesInRadius(w,player.position(),4,player).forEach(e->{CombatUtil.dealDamage(e,player,dmg);CombatUtil.knockback(e,player.position(),-0.5);});}
            if(player.tickCount%2==0)ParticleUtil.ring(w,player.position(),3,15,ParticleUtil.dust(0.8f,0.5f,0.2f,1.2f),0.5);}
    }
}