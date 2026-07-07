package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;
public class WeldQuirk extends Quirk {
    public WeldQuirk(){super("weld","Weld",QuirkTier.EMITTER);
    float[]d={0,4f,4.4f,4.8f,5.2f,6f,6.5f,7f,7.5f,8f,9f};float[]m={0,18f,17f,16f,15f,14f,13f,12f,11f,10f,8f};int[]c={0,160,155,150,145,140,130,120,110,105,100};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("weld_armour","Weld Armour","Protective plate: next 3 hits deal 2 fewer hearts each.",4,0){
        {manaCost[1]=20;manaCost[2]=18;manaCost[3]=15;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("weld_armour_charges",3);
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,200,1,false,true));
            ParticleUtil.playerAura((ServerLevel)p.level(),p,ParticleUtil.dust(1f,0.9f,0.1f,1.5f),20);
            SoundUtil.weldActivate(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("spark_burst","Spark Burst","Omni-directional weld sparks: 5 hearts in 3-block radius.",6,1){
        {damage[1]=5;damage[2]=6;damage[3]=7;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=240;cooldown[2]=200;cooldown[3]=160;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),3,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
            ParticleUtil.burst((ServerLevel)p.level(),p.position().add(0,1,0),30,ParticleUtil.dust(1f,0.9f,0.1f,1.5f),0.5);
            SoundUtil.weldActivate(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("fusion_bomb","Fusion Bomb","Weld two mobs together: they collide for 10 hearts each.",8,2){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=30;manaCost[2]=27;manaCost[3]=24;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();
            java.util.List<net.minecraft.world.entity.LivingEntity> targets=CombatUtil.getEntitiesInRadius(w,p.position(),10,p);
            if(targets.size()>=2){CombatUtil.dealDamage(targets.get(0),p,getScaledDamage(l));CombatUtil.dealDamage(targets.get(1),p,getScaledDamage(l));
                CombatUtil.knockback(targets.get(0),targets.get(1).position(),2);CombatUtil.knockback(targets.get(1),targets.get(0).position(),2);}
            SoundUtil.weldActivate(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("atomic_bond","Atomic Bond","Fully welds one target: 8s no movement/attack.",10,3){
        {manaCost[1]=40;manaCost[2]=36;manaCost[3]=32;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,5);
            if(t!=null){CombatUtil.root(t,CombatUtil.scaleCC(8,t instanceof ServerPlayer));CombatUtil.weaken(t,8,3);
                ParticleUtil.sphere((ServerLevel)p.level(),t.position().add(0,1,0),1,25,ParticleUtil.dust(1f,0.9f,0.1f,2f));}
            SoundUtil.weldActivate(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        var t=CombatUtil.getLookedAtEntity(player,3+lv*0.2);
        if(t!=null){CombatUtil.dealDamage(t,player,getScaledDamage(lv));CombatUtil.root(t,CombatUtil.scaleCC(5,t instanceof ServerPlayer));
            ParticleUtil.sphere((ServerLevel)player.level(),t.position().add(0,1,0),0.8,15,ParticleUtil.dust(1f,0.9f,0.1f,1.5f));}
        SoundUtil.weldActivate(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){if(player.tickCount%15==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(1f,0.9f,0.1f,0.6f),1);}
}