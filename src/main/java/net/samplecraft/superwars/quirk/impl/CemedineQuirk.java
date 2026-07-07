package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class CemedineQuirk extends Quirk {
    public CemedineQuirk(){super("cemedine","Cemedine",QuirkTier.EMITTER);
    for(int i=1;i<=10;i++){manaCostByLevel[i]=18f-i*0.5f;cooldownByLevel[i]=200-i*10;}
    addSubAbility(new SubAbility("glue_bomb","Glue Bomb","Sticky bomb: roots all in 3-block radius for 5s.",4,0){
        {manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=260;cooldown[2]=220;cooldown[3]=180;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle();Vec3 target=p.getEyePosition().add(look.scale(10));
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),target,3,p).forEach(e->CombatUtil.root(e,CombatUtil.scaleCC(5,e instanceof ServerPlayer)));
            ParticleUtil.sphere((ServerLevel)p.level(),target,3,30,ParticleUtil.dust(0.8f,0.8f,0.7f,1.5f));
            SoundUtil.glueSpray(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("hardened_shield","Hardened Shield","Spray glue on self: absorbs next 10 hearts.",6,1){
        {manaCost[1]=25;manaCost[2]=22;manaCost[3]=20;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,200,4,false,true));
            ParticleUtil.playerAura((ServerLevel)p.level(),p,ParticleUtil.dust(0.8f,0.8f,0.7f,1.5f),20);
            SoundUtil.glueSpray(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("cemedine_trap","Cemedine Trap","Invisible floor trap: first entity rooted 8s.",8,2){
        {manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 tp=p.getEyePosition().add(p.getLookAngle().scale(6));
            c.setActiveData("glue_trap_pos",tp);c.setActiveData("glue_trap_ticks",200);c.setActiveData("glue_trap_dur",8+l);
            SoundUtil.glueSpray(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("glue_flood","Glue Flood","Glue flood in 7-block radius: root 6s + 2 hearts/s.",10,3){
        {manaCost[1]=45;manaCost[2]=40;manaCost[3]=35;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),7,p).forEach(e->{CombatUtil.root(e,CombatUtil.scaleCC(6,e instanceof ServerPlayer));CombatUtil.dealDamage(e,p,2);});
            c.setActiveData("glue_flood_ticks",120);
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),7,60,ParticleUtil.dust(0.8f,0.8f,0.7f,1.5f));
            SoundUtil.glueSpray(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        Vec3 look=player.getLookAngle();
        CombatUtil.getEntitiesInCone((ServerLevel)player.level(),player.getEyePosition(),look,5+lv*0.3,20,player).forEach(e->CombatUtil.root(e,CombatUtil.scaleCC(5+lv/2,e instanceof ServerPlayer)));
        ParticleUtil.cone((ServerLevel)player.level(),player.getEyePosition(),look,5+lv*0.3,20,30,ParticleUtil.dust(0.8f,0.8f,0.7f,1.2f));
        SoundUtil.glueSpray(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        Object trap=component.getActiveData("glue_trap_ticks");
        if(trap instanceof Integer t&&t>0){component.setActiveData("glue_trap_ticks",t-1);
            Object pos=component.getActiveData("glue_trap_pos");
            if(pos instanceof Vec3 tp&&!CombatUtil.getEntitiesInRadius(w,tp,1.5,player).isEmpty()){
                int dur=(int)(double)component.getActiveData("glue_trap_dur");
                CombatUtil.getEntitiesInRadius(w,tp,1.5,player).forEach(e->CombatUtil.root(e,dur));
                component.clearActiveData("glue_trap_ticks");ParticleUtil.burst(w,tp.add(0,0.5,0),15,ParticleUtil.dust(0.8f,0.8f,0.7f,1.5f),0.2);}
            if(player.tickCount%10==0&&pos instanceof Vec3 tp2)ParticleUtil.burst(w,tp2.add(0,0.05,0),2,ParticleUtil.dust(0.8f,0.8f,0.7f,0.5f),0.05);}
        Object flood=component.getActiveData("glue_flood_ticks");
        if(flood instanceof Integer t&&t>0){component.setActiveData("glue_flood_ticks",t-1);
            if(t%20==0)CombatUtil.getEntitiesInRadius(w,player.position(),7,player).forEach(e->CombatUtil.dealDamage(e,player,2));
            if(player.tickCount%6==0)ParticleUtil.ring(w,player.position(),5,10,ParticleUtil.dust(0.8f,0.8f,0.7f,0.8f),0.05);}
    }
}