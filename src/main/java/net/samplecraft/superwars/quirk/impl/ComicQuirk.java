package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class ComicQuirk extends Quirk {
    private static final String[]MODES={"BOOM","ZAP","WHAM"};
    public ComicQuirk(){super("comic","Comic",QuirkTier.EMITTER);
    for(int i=1;i<=10;i++){damageByLevel[i]=7f+i*0.6f;manaCostByLevel[i]=22f-i;cooldownByLevel[i]=160-i*8;}
    addSubAbility(new SubAbility("splash","SPLASH","Water wave: 6-block radius, extinguishes fires, knocks back.",4,0){
        {damage[1]=3;damage[2]=4;damage[3]=5;manaCost[1]=20;manaCost[2]=18;manaCost[3]=16;cooldown[1]=200;cooldown[2]=170;cooldown[3]=140;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),6,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.knockback(e,p.position(),2);e.setRemainingFireTicks(0);});
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),6,40,ParticleTypes.SPLASH);SoundUtil.comicEffect(p,"SPLASH");setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("fwoosh","FWOOSH","Fire burst cone: 8 hearts + 2s fire.",6,1){
        {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=24;manaCost[2]=22;manaCost[3]=20;cooldown[1]=260;cooldown[2]=220;cooldown[3]=180;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle();
            CombatUtil.getEntitiesInCone((ServerLevel)p.level(),p.getEyePosition(),look,6,20,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.ignite(e,2);});
            ParticleUtil.cone((ServerLevel)p.level(),p.getEyePosition(),look,6,20,40,ParticleTypes.FLAME);SoundUtil.comicEffect(p,"FWOOSH");setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("crunch","CRUNCH","Sound wave: 10 hearts in 5-block radius + 3s Slowness.",8,2){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=30;manaCost[2]=27;manaCost[3]=24;cooldown[1]=320;cooldown[2]=280;cooldown[3]=240;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),5,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.applyEffect(e, MobEffects.SLOWNESS,3,1);});
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),5,40,ParticleUtil.dust(1f,1f,0.3f,1.5f));SoundUtil.comicEffect(p,"CRUNCH");setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("omnidirectional","OMNIDIRECTIONAL","Random ultimate: one onomatopoeia at 3× max power.",10,3){
        {damage[1]=20;damage[2]=24;damage[3]=28;manaCost[1]=55;manaCost[2]=50;manaCost[3]=45;cooldown[1]=800;cooldown[2]=720;cooldown[3]=640;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),12,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.knockback(e,p.position(),3);});
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),12,80,ParticleUtil.dust(1f,0.8f,0.1f,2f));SoundUtil.comicEffect(p,"BOOM");setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();
        int modeIdx=(int)(component.getActiveData("comic_mode") instanceof Integer mi?mi:0)%MODES.length;
        String mode=MODES[modeIdx];component.setActiveData("comic_mode",modeIdx+1);
        Vec3 look=player.getLookAngle();float dmg=getScaledDamage(lv);
        switch(mode){
            case"BOOM"->{ CombatUtil.getEntitiesInRadius(w,player.position(),4+lv*0.2,player).forEach(e->{CombatUtil.dealDamage(e,player,dmg);CombatUtil.knockback(e,player.position(),2);});
                ParticleUtil.sphere(w,player.position(),4,40,ParticleTypes.EXPLOSION);}
            case"ZAP" ->{ CombatUtil.getEntitiesInCone(w,player.getEyePosition(),look,12,5,player).forEach(e->{CombatUtil.dealDamage(e,player,dmg);CombatUtil.root(e,CombatUtil.scaleCC(2,e instanceof ServerPlayer));});
                ParticleUtil.beam(w,player.getEyePosition(),player.getEyePosition().add(look.scale(12)),0.3,ParticleTypes.ELECTRIC_SPARK);}
            case"WHAM"->{var t=CombatUtil.getLookedAtEntity(player,6);if(t!=null){CombatUtil.dealDamage(t,player,dmg*1.3f);CombatUtil.knockback(t,player.position(),4);}
                ParticleUtil.burst(w,player.position().add(look.scale(4)),25,ParticleTypes.CRIT,0.5);}
        }
        SoundUtil.comicEffect(player,mode);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){if(player.tickCount%20==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(1f,0.9f,0.1f,0.7f),2);}
}