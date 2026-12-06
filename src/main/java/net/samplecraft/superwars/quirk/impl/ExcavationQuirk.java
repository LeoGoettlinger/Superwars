package net.samplecraft.superwars.quirk.impl;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class ExcavationQuirk extends Quirk {
    public ExcavationQuirk(){super("excavation","Excavation",QuirkTier.EMITTER);
    float[]d={0,7f,7.7f,8.4f,9.1f,10.5f,11.4f,12.3f,13.3f,14.4f,15.6f};float[]m={0,22f,21f,20f,19f,18f,17f,16f,15f,14f,12f};int[]c={0,200,195,190,180,175,165,155,145,135,125};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("burrow","Burrow","Dig underground and emerge 10 blocks away: 8 hearts on emergence.",4,0){
        {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=25;manaCost[2]=22;manaCost[3]=20;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle();Vec3 emerge=p.position().add(new Vec3(look.x,0,look.z).normalize().scale(10));
            p.teleportTo(emerge.x,emerge.y,emerge.z);
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),emerge,3,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.launchUp(e,0.8);});
            ParticleUtil.sphere((ServerLevel)p.level(),emerge,3,30,ParticleTypes.CLOUD);
            SoundUtil.excavate(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("rock_barrage","Rock Barrage","4 rocks: 6 hearts each, 15-block range.",6,1){
        {damage[1]=6;damage[2]=8;damage[3]=10;manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
            for(int i=0;i<4;i++){double sp=(i-1.5)*0.2;Vec3 dir=new Vec3(look.x+sp,look.y,look.z).normalize();
                Vec3 end=p.getEyePosition().add(dir.scale(15));
                CombatUtil.getEntitiesInRadius(w,end,1.5,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
                ParticleUtil.burst(w,end,12,ParticleTypes.CLOUD,0.3);}
            SoundUtil.excavate(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("trench","Trench","Digs 10-block trench instantly for terrain denial.",8,2){
        {manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle();look=new Vec3(look.x,0,look.z).normalize();
            ServerLevel w=(ServerLevel)p.level();
            for(int i=1;i<=10;i++){net.minecraft.core.BlockPos bp=net.minecraft.core.BlockPos.containing(p.position().add(look.scale(i)));
                for(int y=0;y>-3;y--){net.minecraft.core.BlockPos dp=bp.offset(0,y,0);if(w.getBlockState(dp).isSolid())w.destroyBlock(dp, false);}}
            ParticleUtil.cone(w,p.position(),look,10,10,40,ParticleTypes.CLOUD);
            SoundUtil.excavate(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("earthbreaker","Earthbreaker","ULTIMATE: 10×10 ground collapse, 15 hearts, drops entities 3 blocks.",10,3){
        {damage[1]=15;damage[2]=18;damage[3]=22;manaCost[1]=55;manaCost[2]=50;manaCost[3]=45;cooldown[1]=800;cooldown[2]=720;cooldown[3]=640;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();Vec3 center=p.position().add(p.getLookAngle().scale(8));
            CombatUtil.getEntitiesInRadius(w,center,10,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));e.setDeltaMovement(e.getDeltaMovement().x,-0.5,e.getDeltaMovement().z);e.syncVelocity=true;});
            ParticleUtil.sphere(w,center,10,80,ParticleTypes.CLOUD);
            SoundUtil.excavate(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();double r=4+lv*0.4;
        CombatUtil.getEntitiesInRadius(w,player.position(),r,player).forEach(e->{CombatUtil.dealDamage(e,player,getScaledDamage(lv));CombatUtil.launchUp(e,0.6+lv*0.05);});
        for(int i=1;i<=3;i++)ParticleUtil.ring(w,player.position(),i*1.2,20,ParticleTypes.CLOUD,0.1+i*0.2);
        SoundUtil.excavate(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){if(player.tickCount%15==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleTypes.CLOUD,2);}
    @Override public void applyPassive(ServerPlayer player,QuirkComponent component){player.addEffect(new MobEffectInstance(MobEffects.HASTE,Integer.MAX_VALUE,1,false,false));}
    @Override public void removePassive(ServerPlayer player,QuirkComponent component){player.removeEffect(MobEffects.HASTE);}
}