package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class MushroomQuirk extends Quirk {
    public MushroomQuirk(){super("mushroom","Mushroom",QuirkTier.EMITTER);
    for(int i=1;i<=10;i++){manaCostByLevel[i]=20f-i;cooldownByLevel[i]=240-i*10;}
    addSubAbility(new SubAbility("spore_bomb","Spore Bomb","Concentrated spore: 3 hearts + Poison II for 4s.",4,0){
        {damage[1]=3;damage[2]=4;damage[3]=5;manaCost[1]=20;manaCost[2]=18;manaCost[3]=16;cooldown[1]=220;cooldown[2]=190;cooldown[3]=160;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,12);
            if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.poison(t,4,1);}
            ParticleUtil.cone((ServerLevel)p.level(),p.getEyePosition(),p.getLookAngle(),12,5,15,ParticleUtil.dust(0.9f,0.9f,0.9f,1.2f));
            SoundUtil.sporeRelease(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("mycelium_walk","Mycelium Walk","Ground mycelium trail for 10s: Poison + Slowness.",6,1){
        {manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("mycelium_ticks",200+(l-1)*20);
            SoundUtil.sporeRelease(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("giant_shroom","Giant Shroom","Spawns stationary shroom releasing spores for 12s.",8,2){
        {manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 pos=p.position().add(p.getLookAngle().scale(4));
            c.setActiveData("shroom_pos",pos);c.setActiveData("shroom_ticks",240+(l-1)*20);
            ParticleUtil.burst((ServerLevel)p.level(),pos.add(0, 1, 0),20,ParticleUtil.dust(0.9f,0.9f,0.9f,1.5f),0.3);
            SoundUtil.sporeRelease(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("bloom_burst","Bloom Burst","ULTIMATE: Poison II + Slowness II + Blindness in 12 blocks.",10,3){
        {manaCost[1]=50;manaCost[2]=45;manaCost[3]=40;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),12,p).forEach(e->{CombatUtil.poison(e,4,1);CombatUtil.applyEffect(e, MobEffects.SLOWNESS,4,1);CombatUtil.blind(e,CombatUtil.scaleCC(4,e instanceof ServerPlayer));});
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),12,80,ParticleUtil.dust(0.9f,0.9f,0.9f,1.5f));
            SoundUtil.sporeRelease(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();double r=6+lv*0.4;
        CombatUtil.getEntitiesInRadius(w,player.position(),r,player).forEach(e->CombatUtil.poison(e,2+lv/4,0));
        ParticleUtil.sphere(w,player.position(),r,50,ParticleUtil.dust(0.9f,0.9f,0.9f,1.2f));
        SoundUtil.sporeRelease(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        // Mycelium trail
        Object mt=component.getActiveData("mycelium_ticks");
        if(mt instanceof Integer t&&t>0){component.setActiveData("mycelium_ticks",t-1);
            if(player.tickCount%10==0){CombatUtil.getEntitiesInRadius(w,player.position(),2,player).forEach(e->{CombatUtil.poison(e,2,0);CombatUtil.applyEffect(e, MobEffects.SLOWNESS,2,0);});
                ParticleUtil.burst(w,player.position(),5,ParticleUtil.dust(0.9f,0.9f,0.9f,0.8f),0.15);}}
        // Giant shroom
        Object st=component.getActiveData("shroom_ticks");
        if(st instanceof Integer t&&t>0){component.setActiveData("shroom_ticks",t-1);
            Object sp=component.getActiveData("shroom_pos");
            if(sp instanceof Vec3 pos&&player.tickCount%20==0){CombatUtil.getEntitiesInRadius(w,pos,5,player).forEach(e->CombatUtil.poison(e,3,0));
                ParticleUtil.sphere(w,pos.add(0, 1, 0),3,20,ParticleUtil.dust(0.9f,0.9f,0.9f,1f));}}
        if(player.tickCount%20==0)ParticleUtil.playerAura(w,player,ParticleUtil.dust(0.9f,0.9f,0.9f,0.6f),2);
    }
}