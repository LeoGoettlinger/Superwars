package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class BlackHoleQuirk extends Quirk {
    public BlackHoleQuirk(){super("black_hole","Black Hole",QuirkTier.EMITTER);
    for(int i=1;i<=10;i++){damageByLevel[i]=4f+i*0.4f;manaCostByLevel[i]=8f;cooldownByLevel[i]=160-i*8;}
    addSubAbility(new SubAbility("singularity","Singularity","Fixed black-hole point for 5s pulling all entities within 5 blocks.",4,0){
        {manaCost[1]=30;manaCost[2]=27;manaCost[3]=24;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 pos=p.getEyePosition().add(p.getLookAngle().scale(10));
            c.setActiveData("singularity_pos",pos);c.setActiveData("singularity_ticks",100+(l-1)*20);
            ParticleUtil.sphere((ServerLevel)p.level(),pos,2,20,ParticleTypes.PORTAL);
            SoundUtil.blackHoleOpen(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("void_pulse","Void Pulse","Fast-moving black sphere: 10 hearts + 4-block knockback.",6,1){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
            Vec3 end=p.getEyePosition().add(look.scale(15));
            CombatUtil.getEntitiesInRadius(w,end,2,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.knockback(e,end,3);});
            ParticleUtil.beam(w,p.getEyePosition(),end,0.3,ParticleTypes.PORTAL);ParticleUtil.sphere(w,end,2,20,ParticleTypes.PORTAL);
            SoundUtil.blackHoleOpen(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("disintegration_ray","Disintegration Ray","Sustained beam disintegrating blocks + entities.",8,2){
        {damage[1]=4;damage[2]=5;damage[3]=6;manaCost[1]=8;cooldown[1]=200;cooldown[2]=170;cooldown[3]=140;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("disint_ray_ticks",60+(l-1)*10);
            SoundUtil.blackHoleOpen(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("event_horizon","Event Horizon","ULTIMATE: 15-block pull, 10 hearts/s, 5s.",10,3){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=60;manaCost[2]=54;manaCost[3]=48;cooldown[1]=1200;cooldown[2]=1080;cooldown[3]=960;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("event_horizon_ticks",100);c.setActiveData("event_horizon_dps",getScaledDamage(l));
            SoundUtil.blackHoleOpen(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        boolean active=component.isToggleActive("black_hole_active");int lv=component.getQuirkLevel();
        if(active){component.setToggle("black_hole_active",false);component.setCooldown("primary",(int)(cooldownByLevel[lv]*net.samplecraft.superwars.config.SuperwarsConfig.get().cooldownMultiplier));return true;}
        if(!checkCooldown(player,component))return false;if(!checkAndConsumeMana(player,lv))return false;
        component.setToggle("black_hole_active",true);SoundUtil.blackHoleOpen(player);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();int lv=component.getQuirkLevel();
        if(component.isToggleActive("black_hole_active")){
            ManaComponent mana=ManaComponent.get(player);
            if(mana==null||!mana.consumeRaw(8f/20f)){component.setToggle("black_hole_active",false);return;}
            Vec3 look=player.getLookAngle();double range=5+lv*0.5;
            CombatUtil.getEntitiesInCone(w,player.getEyePosition(),look,range,15,player).forEach(e->{
                if(player.tickCount%20==0)CombatUtil.dealDamage(e,player,getScaledDamage(lv));
                Vec3 pull=player.position().subtract(e.position()).normalize().scale(0.2);e.setDeltaMovement(e.getDeltaMovement().add(pull));e.syncVelocity=true;});
            if(player.tickCount%3==0)ParticleUtil.cone(w,player.getEyePosition(),look,range,15,10,ParticleTypes.PORTAL);}
        // Singularity
        Object st=component.getActiveData("singularity_ticks");
        if(st instanceof Integer t&&t>0){component.setActiveData("singularity_ticks",t-1);
            Object sp=component.getActiveData("singularity_pos");
            if(sp instanceof Vec3 pos){CombatUtil.getEntitiesInRadius(w,pos,5,player).forEach(e->{Vec3 pull=pos.subtract(e.position()).normalize().scale(0.25);e.setDeltaMovement(e.getDeltaMovement().add(pull));e.syncVelocity=true;});
                if(player.tickCount%5==0)ParticleUtil.sphere(w,pos,3,10,ParticleTypes.PORTAL);}}
        // Event horizon
        Object eh=component.getActiveData("event_horizon_ticks");
        if(eh instanceof Integer t&&t>0){component.setActiveData("event_horizon_ticks",t-1);
            float dps=(float)(double)component.getActiveData("event_horizon_dps");
            if(t%20==0)CombatUtil.getEntitiesInRadius(w,player.position(),15,player).forEach(e->{CombatUtil.dealDamage(e,player,dps);Vec3 pull=player.position().subtract(e.position()).normalize().scale(0.4);e.setDeltaMovement(pull);e.syncVelocity=true;});
            if(player.tickCount%4==0){ParticleUtil.sphere(w,player.position(),15,20,ParticleTypes.PORTAL);ParticleUtil.sphere(w,player.position(),5,15,ParticleTypes.PORTAL);}}
    }
}