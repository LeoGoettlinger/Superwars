package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;
import net.samplecraft.superwars.util.SoundUtil;
import java.util.List;
import java.util.UUID;

/** Quirk: Steel (Tetsutetsu Tetsutetsu) — mirrors Hardening with silver-grey metallic visuals */
public class SteelQuirk extends Quirk {
    private static final float[]MANA={0,10f,10f,9f,9f,8f,8f,7f,7f,6f,5f};
    private static final int[]CD={0,60,55,50,45,40,35,30,25,20,15};
    private static final Identifier RESIST=Identifier.fromNamespaceAndPath("superwars","steel_resist");
    private static final Identifier MELEE=Identifier.fromNamespaceAndPath("superwars","steel_melee");

    public SteelQuirk(){
        super("steel","Steel",QuirkTier.TRANSFORMATION);
        for(int i=1;i<=10;i++){manaCostByLevel[i]=MANA[i];cooldownByLevel[i]=CD[i];}

        addSubAbility(new SubAbility("steel_spike","Steel Spike","Fires a metal spike: 4 hearts, 20% armour pierce.",4,0){
            {damage[1]=4;damage[2]=6;damage[3]=8;manaCost[1]=18;manaCost[2]=16;manaCost[3]=14;cooldown[1]=180;cooldown[2]=150;cooldown[3]=120;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                LivingEntity t=CombatUtil.getLookedAtEntity(p,15);
                if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.knockback(t,p.position(),1);}
                ParticleUtil.beam((ServerLevel)p.level(),p.getEyePosition(),t!=null?t.position().add(0,1,0):p.getEyePosition().add(p.getLookAngle().scale(15)),0.4,ParticleUtil.dust(0.7f,0.7f,0.7f,1.5f));
                SoundUtil.steelHarden(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("metal_fist","Metal Fist","Charged punch while hardened: 11 hearts + 1s stun.",6,1){
            {damage[1]=11;damage[2]=13;damage[3]=15;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=240;cooldown[2]=200;cooldown[3]=160;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(!c.isToggleActive("steel_hardened")){p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cMust be in Steel form!"));return false;}
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                LivingEntity t=CombatUtil.getLookedAtEntity(p,5);
                if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.root(t,CombatUtil.scaleCC(1,t instanceof ServerPlayer));}
                SoundUtil.bigFistSmash((ServerLevel)p.level(),p.position());setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("supersteel","Supersteel","5s near-invulnerability: 80% damage resistance.",8,2){
            {manaCost[1]=35;manaCost[2]=30;manaCost[3]=25;cooldown[1]=500;cooldown[2]=450;cooldown[3]=400;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,100+(l-1)*20,3,false,true));
                ParticleUtil.playerAura((ServerLevel)p.level(),p,ParticleUtil.dust(0.7f,0.7f,0.7f,2f),30);
                SoundUtil.hardenActivate(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("iron_maiden","Iron Maiden","Fully encased: immune to status effects 10s, melee only.",10,3){
            {manaCost[1]=50;manaCost[2]=45;manaCost[3]=40;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                c.setActiveData("iron_maiden_ticks",200+(l-1)*20);
                p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,200+(l-1)*20,4,false,true));
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,200+(l-1)*20,4,false,false));
                ParticleUtil.playerAura((ServerLevel)p.level(),p,ParticleUtil.dust(0.8f,0.8f,0.8f,2f),40);
                SoundUtil.hardenActivate(p);setCooldown(c,l);return true;}
        });
    }

    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        boolean hardened=component.isToggleActive("steel_hardened");int lv=component.getQuirkLevel();
        if(hardened){
            component.setToggle("steel_hardened",false);removeEffects(player);
            SoundUtil.hardenDeactivate(player);
            component.setCooldown("primary",(int)(CD[lv]*net.samplecraft.superwars.config.SuperwarsConfig.get().cooldownMultiplier));
        }else{
            if(!checkCooldown(player,component))return false;
            component.setToggle("steel_hardened",true);applyEffects(player,lv);SoundUtil.hardenActivate(player);}
        return true;
    }

    private void applyEffects(ServerPlayer p,int lv){
        float r=0.28f+(lv-1)*0.025f,m=0.35f+(lv-1)*0.025f;
        var ra=p.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        var ma=p.getAttribute(Attributes.ATTACK_DAMAGE);
        if(ra!=null){ra.removeModifier(RESIST);ra.addOrUpdateTransientModifier(new AttributeModifier(RESIST,r,AttributeModifier.Operation.ADD_VALUE));}
        if(ma!=null){ma.removeModifier(MELEE);ma.addOrUpdateTransientModifier(new AttributeModifier(MELEE,m,AttributeModifier.Operation.ADD_MULTIPLIED_BASE));}
        if(lv<10)p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,Integer.MAX_VALUE,0,false,false));
    }
    private void removeEffects(ServerPlayer p){
        var ra=p.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        var ma=p.getAttribute(Attributes.ATTACK_DAMAGE);
        if(ra!=null)ra.removeModifier(RESIST);if(ma!=null)ma.removeModifier(MELEE);
        p.removeEffect(MobEffects.SLOWNESS);}

    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        if(component.isToggleActive("steel_hardened")){
            ManaComponent mana=ManaComponent.get(player);
            if(mana==null||!mana.consumeRaw(5f/20f)){component.setToggle("steel_hardened",false);removeEffects(player);}
            else if(player.tickCount%8==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.7f,0.7f,0.7f,1.2f),3);}
    }
    @Override public void removePassive(ServerPlayer player,QuirkComponent component){
        component.setToggle("steel_hardened",false);removeEffects(player);}
}
