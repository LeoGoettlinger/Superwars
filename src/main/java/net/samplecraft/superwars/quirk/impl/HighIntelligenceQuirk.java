package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class HighIntelligenceQuirk extends Quirk {
    public HighIntelligenceQuirk(){super("high_intelligence","High Intelligence",QuirkTier.SUPPORT);
    for(int i=1;i<=10;i++){manaCostByLevel[i]=15f-i*0.5f;cooldownByLevel[i]=600-i*30;}
    addSubAbility(new SubAbility("rapid_calculation","Rapid Calculation","All Quirk cooldowns reduced by 30% for 5s.",4,0){
        {manaCost[1]=20;manaCost[2]=18;manaCost[3]=15;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("rapid_calc_ticks",100+(l-1)*10);
            SoundUtil.tacticalScan(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("predictive_dodge","Predictive Dodge","Auto-dodge next melee for 6s.",6,1){
        {manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("predictive_dodge_ready",true);
            p.addEffect(new MobEffectInstance(MobEffects.SPEED,120+(l-1)*10,0,false,true));
            SoundUtil.tacticalScan(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("strategic_command","Strategic Command","Mark one target: all players deal +20% to it for 10s.",8,2){
        {manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,20);
            if(t!=null){t.addEffect(new MobEffectInstance(MobEffects.GLOWING,200+(l-1)*20,0,false,true));t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,200+(l-1)*20,0,false,true));}
            SoundUtil.tacticalScan(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("genius_protocol","Genius Protocol","Reveal all traps, invisible players in 30s.",10,3){
        {manaCost[1]=40;manaCost[2]=36;manaCost[3]=32;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            // Apply Glowing to ALL entities within 50 blocks
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),50,null).forEach(e->e.addEffect(new MobEffectInstance(MobEffects.GLOWING,600,0,false,true)));
            SoundUtil.tacticalScan(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        int dur=200+lv*20;
        CombatUtil.getEntitiesInRadius((ServerLevel)player.level(),player.position(),15+lv,player).forEach(e->e.addEffect(new MobEffectInstance(MobEffects.GLOWING,dur,0,false,true)));
        player.addEffect(new MobEffectInstance(MobEffects.HASTE,dur,0,false,true));
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§eAll entities in "+(15+lv)+" blocks revealed for §f"+(dur/20)+"s§e!"));
        SoundUtil.tacticalScan(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        Object rct=component.getActiveData("rapid_calc_ticks");
        if(rct instanceof Integer t&&t>0){component.setActiveData("rapid_calc_ticks",t-1);}
        if(player.tickCount%20==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.8f,0.9f,1f,0.6f),2);}
}