package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class HomingQuirk extends Quirk {
    public HomingQuirk(){super("homing","Homing",QuirkTier.EMITTER);
    float[]d={0,8f,8.8f,9.6f,10.4f,12f,12.9f,13.9f,15f,16.2f,17.5f};float[]m={0,15f,14f,13f,12f,11f,10f,9f,8f,7f,6f};int[]c={0,80,77,74,71,68,65,62,59,56,53};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("rapid_fire","Rapid Fire","3 homing shots in 1.5s, 8 hearts each.",4,0){
        {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=35;manaCost[2]=31;manaCost[3]=27;cooldown[1]=260;cooldown[2]=230;cooldown[3]=200;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("rapid_fire_count",3);c.setActiveData("rapid_fire_ticks",30);c.setActiveData("rapid_fire_dmg",getScaledDamage(l));
            SoundUtil.homingShot(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("armour_pierce","Armour Pierce","Special round: ignores 40% armour.",6,1){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=220;cooldown[2]=190;cooldown[3]=160;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,60+l*10);
            if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.weaken(t,4,1);
                ParticleUtil.beam((ServerLevel)p.level(),p.getEyePosition(),t.position().add(0,1,0),0.4,ParticleUtil.dust(1f,1f,0.5f,1.5f));}
            SoundUtil.homingShot(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("ricochet","Ricochet Shot","Bullet bounces between up to 3 entities.",8,2){
        {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=25;manaCost[2]=22;manaCost[3]=20;cooldown[1]=280;cooldown[2]=250;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();
            List<LivingEntity> targets=CombatUtil.getEntitiesInRadius(w,p.position(),60+l*10,p);
            float dmg=getScaledDamage(l);LivingEntity prev=null;
            for(int i=0;i<3&&i<targets.size();i++){LivingEntity t=targets.get(i);CombatUtil.dealDamage(t,p,dmg*(float)Math.pow(0.8,i));
                if(prev!=null)ParticleUtil.beam(w,prev.position().add(0,1,0),t.position().add(0,1,0),0.4,ParticleUtil.dust(1f,1f,0.5f,1.2f));prev=t;dmg*=0.8f;}
            SoundUtil.homingShot(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("dead_eye","Dead Eye","2s charge guaranteed crit: 20 hearts, stun 1.5s.",10,3){
        {damage[1]=20;damage[2]=24;damage[3]=28;manaCost[1]=40;manaCost[2]=36;manaCost[3]=32;cooldown[1]=500;cooldown[2]=450;cooldown[3]=400;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            return activate(p,c,l,0);
        }
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l,int held){
            if(held<40){p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§eCharge Dead Eye for 2s!"));return false;}
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,150+l*10);
            if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.root(t,CombatUtil.scaleCC(2,t instanceof ServerPlayer));
                ParticleUtil.beam((ServerLevel)p.level(),p.getEyePosition(),t.position().add(0,1,0),0.3,ParticleUtil.dust(1f,0.8f,0f,2f));}
            SoundUtil.homingHit((ServerLevel)p.level(),p.position());setCooldown(c,l);return true;}});}

    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();double range=60+lv*9;
        var t=CombatUtil.getLookedAtEntity(player,range);
        if(t==null)CombatUtil.getEntitiesInRadius(w,player.position(),range,player).stream()
            .filter(LivingEntity::isAlive)
            .min(Comparator.comparingDouble(e->e.distanceToSqr(player.position())))
            .ifPresent(e->{
                CombatUtil.dealDamage(e,player,getScaledDamage(lv));
                ParticleUtil.beam(w,player.getEyePosition(),e.position().add(0,1,0),0.4,ParticleUtil.dust(1f,1f,0.5f,1.2f));});
        else{CombatUtil.dealDamage(t,player,getScaledDamage(lv));
            ParticleUtil.beam(w,player.getEyePosition(),t.position().add(0,1,0),0.4,ParticleUtil.dust(1f,1f,0.5f,1.5f));SoundUtil.homingHit(w,t.position());}
        SoundUtil.homingShot(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        Object rft=component.getActiveData("rapid_fire_ticks");Object rfc=component.getActiveData("rapid_fire_count");
        if(rft instanceof Integer t&&t>0&&rfc instanceof Integer ct&&ct>0){component.setActiveData("rapid_fire_ticks",t-1);
            if(t%10==0){float dmg=component.getActiveFloat("rapid_fire_dmg");
                var target=CombatUtil.getLookedAtEntity(player,80);
                if(target!=null){CombatUtil.dealDamage(target,player,dmg);ParticleUtil.beam((ServerLevel)player.level(),player.getEyePosition(),target.position().add(0,1,0),0.4,ParticleUtil.dust(1f,1f,0.5f,1.2f));SoundUtil.homingHit((ServerLevel)player.level(),target.position());}
                component.setActiveData("rapid_fire_count",ct-1);}}
        if(player.tickCount%15==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(1f,1f,0.5f,0.6f),1);}
}