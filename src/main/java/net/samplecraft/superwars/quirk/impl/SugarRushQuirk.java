package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;

import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;
import net.samplecraft.superwars.util.SoundUtil;
import java.util.UUID;

/** Quirk: Sugar Rush (Rikido Sato) */
public class SugarRushQuirk extends Quirk {
    private static final float[]MANA={0,20f,19f,18f,17f,16f,15f,14f,13f,12f,10f};
    private static final int[]CD={0,600,570,540,510,480,450,420,390,360,330};
    private static final UUID ATK_MODIFIER=UUID.fromString("a7b8c9d0-e1f2-3456-0123-456789abcdef");

    public SugarRushQuirk(){
        super("sugar_rush","Sugar Rush",QuirkTier.ACCUMULATION);
        for(int i=1;i<=10;i++){manaCostByLevel[i]=MANA[i];cooldownByLevel[i]=CD[i];}

        addSubAbility(new SubAbility("hyper_fist","Hyper Fist","While in rush: 12 hearts + 5-block launch.",4,0){
            {damage[1]=12;damage[2]=14;damage[3]=16;manaCost[1]=15;manaCost[2]=13;manaCost[3]=11;cooldown[1]=200;cooldown[2]=170;cooldown[3]=140;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(!c.isToggleActive("sugar_rush")){p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cActivate Sugar Rush first!"));return false;}
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                var t=CombatUtil.getLookedAtEntity(p,4);
                if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.knockback(t,p.position(),3);}
                ParticleUtil.burst((ServerLevel)p.level(),p.position(),30,ParticleUtil.dust(1f,0.3f,0.3f,1.5f),0.4);
                SoundUtil.sugarRushActivate(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("sugar_crash_counter","Sugar Crash Counter","Counter for 50% of incoming damage during rush.",6,1){
            {manaCost[1]=0;cooldown[1]=20;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§eSugar Crash Counter: passive — auto-counters while in rush."));return true;}
        });
        addSubAbility(new SubAbility("overdose_rush","Overdose Rush","Consume 3 sugar for triple power, Slowness III after.",8,2){
            {manaCost[1]=5;manaCost[2]=4;manaCost[3]=3;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                c.setActiveData("sugar_rush_multiplier",3f);
                c.setActiveData("overdose_ticks",300+(l-1)*20);
                SoundUtil.sugarRushActivate(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("ten_sugar_max","10-Sugar Maximum","ULTIMATE: Berserk state — ×3 melee, immune to knockback for 8s.",10,3){
            {manaCost[1]=60;manaCost[2]=55;manaCost[3]=50;cooldown[1]=1200;cooldown[2]=1080;cooldown[3]=960;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                c.setActiveData("berserk_ticks",160);
                p.addEffect(new MobEffectInstance(MobEffects.STRENGTH,160,3,false,true));
                p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,160,2,false,true));
                p.addEffect(new MobEffectInstance(MobEffects.SPEED,160,2,false,true));
                for(int i=0;i<5;i++)ParticleUtil.ring((ServerLevel)p.level(),p.position(),2+i,15,ParticleUtil.dust(1f,0.4f,0.4f,1.5f),0.1);
                SoundUtil.sugarRushActivate(p);setCooldown(c,l);return true;}
        });
    }

    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        boolean active=component.isToggleActive("sugar_rush");
        int lv=component.getQuirkLevel();
        if(active){
            component.setToggle("sugar_rush",false);
            player.removeEffect(MobEffects.STRENGTH);
            player.removeEffect(MobEffects.SPEED);
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,60,2,false,true));
            component.setCooldown("primary",(int)(CD[lv]*net.samplecraft.superwars.config.SuperwarsConfig.get().cooldownMultiplier));
            return true;
        }
        if(!checkCooldown(player,component))return false;
        // Try to consume sugar from inventory
        boolean hasSugar=false;
        ManaComponent mana=ManaComponent.get(player);
        for(int i=0;i<player.getInventory().getContainerSize();i++){
            var stack=player.getInventory().getItem(i);
            if(stack.is(net.minecraft.world.item.Items.SUGAR)&&!stack.isEmpty()){stack.shrink(1);hasSugar=true;break;}
        }
        float manaCost=hasSugar?5f:MANA[lv];
        if(mana==null||!mana.consume(manaCost)){sendNoManaMessage(player);return false;}

        component.setToggle("sugar_rush",true);
        int dur=300+lv*20;float mult=component.getActiveData("sugar_rush_multiplier") instanceof Float f?f:1f;
        int strength=(int)(mult*lv/3);
        player.addEffect(new MobEffectInstance(MobEffects.STRENGTH,dur,Math.min(strength,3),false,true));
        player.addEffect(new MobEffectInstance(MobEffects.SPEED,dur,1,false,true));
        ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(1f,0.4f,0.4f,1.5f),20);
        SoundUtil.sugarRushActivate(player);setCooldown(component,lv);return true;
    }

    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        if(component.isToggleActive("sugar_rush")&&player.tickCount%8==0)
            ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(1f,0.4f,0.4f,0.8f),3);
        Object bt=component.getActiveData("berserk_ticks");
        if(bt instanceof Integer t&&t>0){component.setActiveData("berserk_ticks",t-1);
            if(player.tickCount%5==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(1f,0.2f,0.2f,1.5f),4);}
    }
}
