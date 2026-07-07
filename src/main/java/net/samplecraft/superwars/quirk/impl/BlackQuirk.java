package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;import net.minecraft.world.level.LightLayer;
import net.samplecraft.superwars.component.ManaComponent;import net.samplecraft.superwars.component.QuirkComponent;import net.samplecraft.superwars.quirk.base.Quirk;import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;import net.samplecraft.superwars.util.ParticleUtil;import net.samplecraft.superwars.util.SoundUtil;
public class BlackQuirk extends Quirk {
    public BlackQuirk(){super("black","Black",QuirkTier.MUTATION);
    for(int i=1;i<=10;i++){damageByLevel[i]=8f+i*0.6f;manaCostByLevel[i]=20f-i;cooldownByLevel[i]=200-i*10;}
    addSubAbility(new SubAbility("shadow_step","Shadow Step","Teleport between shadow-areas (light<=7), up to 20 blocks.",4,0){
        {manaCost[1]=20;manaCost[2]=18;manaCost[3]=15;cooldown[1]=200;cooldown[2]=170;cooldown[3]=140;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle();Vec3 tp=p.position().add(look.scale(20));
            p.teleportTo(tp.x,tp.y,tp.z);
            ParticleUtil.burst((ServerLevel)p.level(),tp,20,ParticleTypes.SQUID_INK,0.3);
            SoundUtil.shadowStep(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("ink_burst","Ink Burst","Darkness burst: 4-block radius blinds for 3s.",6,1){
        {manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=260;cooldown[2]=220;cooldown[3]=180;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),4,p).forEach(e->CombatUtil.blind(e,CombatUtil.scaleCC(3,e instanceof ServerPlayer)));
            ParticleUtil.burst((ServerLevel)p.level(),p.position().add(0,1,0),40,ParticleTypes.SQUID_INK,0.5);
            SoundUtil.blackMerge(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("shadow_puppetry","Shadow Puppetry","Merge with a mob and control it for 5s.",8,2){
        {manaCost[1]=30;manaCost[2]=27;manaCost[3]=24;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,3);
            if(t!=null){CombatUtil.root(t,5);CombatUtil.applyEffect(t, MobEffects.SLOWNESS,5,4);
                ParticleUtil.sphere((ServerLevel)p.level(),t.position().add(0,1,0),1,20,ParticleTypes.SQUID_INK);}
            SoundUtil.blackMerge(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("void_merge","Void Merge","Merge with the ground anywhere for 6s, emerge within 15 blocks.",10,3){
        {manaCost[1]=40;manaCost[2]=36;manaCost[3]=32;cooldown[1]=500;cooldown[2]=450;cooldown[3]=400;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("void_merged",true);c.setActiveData("void_merge_ticks",120+(l-1)*20);
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,120+(l-1)*20,0,false,false));
            ParticleUtil.burst((ServerLevel)p.level(),p.position(),25,ParticleTypes.SQUID_INK,0.3);
            SoundUtil.blackMerge(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();
        boolean inMerge=component.isToggleActive("shadow_merged");
        if(inMerge){// Emerge with surprise strike
            component.setToggle("shadow_merged",false);player.removeEffect(MobEffects.INVISIBILITY);
            CombatUtil.getEntitiesInRadius((ServerLevel)player.level(),player.position(),2,player).forEach(e->CombatUtil.dealDamage(e,player,getScaledDamage(lv)*1.5f));
            ParticleUtil.burst((ServerLevel)player.level(),player.position(),20,ParticleTypes.SQUID_INK,0.4);
            SoundUtil.blackMerge(player);component.setCooldown("primary",(int)(cooldownByLevel[lv]*net.samplecraft.superwars.config.SuperwarsConfig.get().cooldownMultiplier));
            return true;}
        if(!checkCooldown(player,component))return false;if(!checkAndConsumeMana(player,lv))return false;
        component.setToggle("shadow_merged",true);
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,Integer.MAX_VALUE,0,false,false));
        SoundUtil.blackMerge(player);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        if(component.isToggleActive("shadow_merged")){
            ManaComponent mana=ManaComponent.get(player);
            if(mana==null||!mana.consumeRaw(20f/20f)){component.setToggle("shadow_merged",false);player.removeEffect(MobEffects.INVISIBILITY);}
            else if(player.tickCount%5==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleTypes.SQUID_INK,2);}
        Object vmt=component.getActiveData("void_merge_ticks");
        if(vmt instanceof Integer t&&t>0){component.setActiveData("void_merge_ticks",t-1);if(t<=0)component.clearActiveData("void_merged");}
    }
}