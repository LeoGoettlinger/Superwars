package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class HornCannonQuirk extends Quirk {
    private int hornCharges=2;private int hornRechargeTimer=0;
    public HornCannonQuirk(){super("horn_cannon","Horn Cannon",QuirkTier.EMITTER);
    float[]d={0,8f,8.8f,9.6f,10.4f,12f,12.9f,13.9f,15f,16.2f,17.5f};float[]m={0,20f,19f,18f,17f,16f,15f,14f,13f,12f,10f};int[]c={0,400,380,360,340,320,300,280,260,240,220};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("double_horn","Double Horn","Fire both horns at two different targets simultaneously.",4,0){
        {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=35;manaCost[2]=32;manaCost[3]=28;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();
            CombatUtil.getEntitiesInRadius(w,p.position(),35,p).stream().limit(2).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.knockback(e,p.position(),2);
                ParticleUtil.beam(w,p.position().add(0,1,0),e.position().add(0,1,0),0.4,ParticleUtil.dust(1f,1f,0.2f,1.5f));});
            SoundUtil.hornFire(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("horn_drill","Horn Drill","Spiralling horn: 10 hearts + 25% armour pierce.",6,1){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=25;manaCost[2]=22;manaCost[3]=20;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,30);if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.knockback(t,p.position(),2.5);}
            ParticleUtil.risingSpiral((ServerLevel)p.level(),t!=null?t.position():p.getEyePosition().add(p.getLookAngle().scale(20)),0.5,20,ParticleUtil.dust(1f,1f,0.2f,1.5f),2);
            SoundUtil.hornFire(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("comet_shower","Comet Shower","All available horns fired at one 2-block target area.",8,2){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=40;manaCost[2]=36;manaCost[3]=32;cooldown[1]=500;cooldown[2]=450;cooldown[3]=400;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();Vec3 target=p.getEyePosition().add(look.scale(20));
            for(int i=0;i<4;i++){Vec3 spread=target.add((Math.random()-0.5)*3,(Math.random()-0.5)*2,(Math.random()-0.5)*3);
                CombatUtil.getEntitiesInRadius(w,spread,1.5,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
                ParticleUtil.burst(w,spread,10,ParticleUtil.dust(1f,1f,0.2f,1.5f),0.3);}
            SoundUtil.hornFire(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("horn_remote","Horn Remote Control","Steer one horn for 3s in 8 directions.",10,3){
        {damage[1]=12;damage[2]=14;damage[3]=16;manaCost[1]=30;manaCost[2]=27;manaCost[3]=24;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,40);if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.knockback(t,p.position(),2);}
            ParticleUtil.beam((ServerLevel)p.level(),p.position().add(0,1,0),t!=null?t.position().add(0,1,0):p.getEyePosition().add(p.getLookAngle().scale(40)),0.4,ParticleUtil.dust(1f,1f,0.1f,2f));
            SoundUtil.hornFire(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();
        var t=CombatUtil.getLookedAtEntity(player,20+lv*1.5);
        if(t!=null){CombatUtil.dealDamage(t,player,getScaledDamage(lv));CombatUtil.knockback(t,player.position(),2);
            ParticleUtil.beam(w,player.position().add(0,1,0),t.position().add(0,1,0),0.4,ParticleUtil.dust(1f,1f,0.2f,1.5f));
            SoundUtil.hornImpact(w,t.position());}
        SoundUtil.hornFire(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){if(player.tickCount%15==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(1f,1f,0.2f,0.8f),2);}
}