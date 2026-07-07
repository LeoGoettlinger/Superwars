package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class SizeQuirk extends Quirk {
    public SizeQuirk(){super("size","Size",QuirkTier.EMITTER);
    for(int i=1;i<=10;i++){damageByLevel[i]=0;manaCostByLevel[i]=15f-i*0.5f;cooldownByLevel[i]=160-i*8;}
    addSubAbility(new SubAbility("micro_barrage","Micro Barrage","4 tiny rock projectiles: 4 hearts each.",4,0){
        {damage[1]=4;damage[2]=5;damage[3]=6;manaCost[1]=20;manaCost[2]=18;manaCost[3]=16;cooldown[1]=220;cooldown[2]=190;cooldown[3]=160;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
            for(int i=0;i<4;i++){double sp=(i-1.5)*0.15;Vec3 dir=new Vec3(look.x+sp,look.y,look.z+sp).normalize();
                Vec3 end=p.getEyePosition().add(dir.scale(15));
                CombatUtil.getEntitiesInRadius(w,end,0.8,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
                ParticleUtil.burst(w,end,8,ParticleUtil.dust(0.7f,0.7f,0.8f,1.2f),0.2);}
            SoundUtil.sizeShift(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("giant_strike","Giant Strike","Enlarges own fist briefly: 12 hearts single punch.",6,1){
        {damage[1]=12;damage[2]=14;damage[3]=16;manaCost[1]=25;manaCost[2]=22;manaCost[3]=20;cooldown[1]=260;cooldown[2]=220;cooldown[3]=180;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,5);
            if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.knockback(t,p.position(),3);}
            ParticleUtil.burst((ServerLevel)p.level(),p.position(),25,ParticleUtil.dust(0.6f,0.6f,1f,1.5f),0.4);
            SoundUtil.sizeShift(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("tiny_trap","Tiny Trap","Shrinks one entity to minuscule size for 10s.",8,2){
        {manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,8);
            if(t!=null){CombatUtil.root(t,CombatUtil.scaleCC(10,t instanceof ServerPlayer));CombatUtil.weaken(t,10,2);
                ParticleUtil.burst((ServerLevel)p.level(),t.position(),15,ParticleUtil.dust(0.6f,0.6f,1f,1.5f),0.2);}
            SoundUtil.sizeShift(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("mass_size_shift","Mass Size Shift","Shrinks all in 8 blocks for 6s: take 1.5x damage.",10,3){
        {manaCost[1]=45;manaCost[2]=40;manaCost[3]=35;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),8,p).forEach(e->{CombatUtil.root(e,CombatUtil.scaleCC(6,e instanceof ServerPlayer));CombatUtil.weaken(e,6,2);});
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),8,60,ParticleUtil.dust(0.6f,0.6f,1f,1.5f));
            SoundUtil.sizeShift(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        var t=CombatUtil.getLookedAtEntity(player,8+lv*0.5);
        if(t!=null){CombatUtil.applyEffect(t, MobEffects.WEAKNESS,8,1);CombatUtil.root(t,CombatUtil.scaleCC(3,t instanceof ServerPlayer));
            ParticleUtil.sphere((ServerLevel)player.level(),t.position().add(0,1,0),0.8,15,ParticleUtil.dust(0.6f,0.6f,1f,1.2f));}
        SoundUtil.sizeShift(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){if(player.tickCount%15==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.6f,0.6f,1f,0.8f),2);}
}