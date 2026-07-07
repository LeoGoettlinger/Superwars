package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;
import net.samplecraft.superwars.util.SoundUtil;

import java.util.UUID;

/** Quirk: Invisibility (Toru Hagakure) */
public class InvisibilityQuirk extends Quirk {

    private static final float[] MANA_PER_S={0,8f,7f,6f,5f,4f,3f,2f,1f,0.5f,0f};
    private static final int[] CD={0,100,90,80,70,60,50,40,30,20,10};
    private static final UUID DETECT_MODIFIER=UUID.fromString("e5f6a7b8-c9d0-1234-ef01-23456789abcd");

    public InvisibilityQuirk(){
        super("invisibility","Invisibility",QuirkTier.MUTATION);
        for(int i=1;i<=10;i++){manaCostByLevel[i]=MANA_PER_S[i];cooldownByLevel[i]=CD[i];}

        addSubAbility(new SubAbility("light_refraction","Light Refraction","Blindness flash: 4-block radius, 3s blind.",4,0){
            {damage[1]=0;manaCost[1]=20;manaCost[2]=18;manaCost[3]=15;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();
                CombatUtil.getEntitiesInRadius(w,p.position(),4,p).forEach(e->CombatUtil.blind(e,CombatUtil.scaleCC(3,e instanceof ServerPlayer)));
                ParticleUtil.burst(w,p.position().add(0,1,0),40,ParticleTypes.END_ROD,0.5);
                SoundUtil.lightRefraction(w,p.position());setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("warp_refraction","Warp Refraction","Blink 8 blocks in look direction.",6,1){
            {manaCost[1]=18;manaCost[2]=16;manaCost[3]=13;cooldown[1]=200;cooldown[2]=170;cooldown[3]=140;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                Vec3 look=p.getLookAngle().normalize().scale(8);
                p.teleportTo(p.getX()+look.x, p.getY(), p.getZ()+look.z);
                SoundUtil.invisActivate(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("dazzle_flash","Dazzle Flash","Concentrated light beam: 6 hearts + 4s blind.",8,2){
            {damage[1]=6;damage[2]=8;damage[3]=10;manaCost[1]=25;manaCost[2]=22;manaCost[3]=20;cooldown[1]=260;cooldown[2]=230;cooldown[3]=200;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                LivingEntity t=CombatUtil.getLookedAtEntity(p,15);
                if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.blind(t,CombatUtil.scaleCC(4,t instanceof ServerPlayer));}
                ParticleUtil.beam((ServerLevel)p.level(),p.getEyePosition(),t!=null?t.position().add(0,1,0):p.getEyePosition().add(p.getLookAngle().scale(15)),0.3,ParticleTypes.END_ROD);
                SoundUtil.lightRefraction((ServerLevel)p.level(),p.position());setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("infrared_manipulation","Infrared Manipulation","×2 damage from behind while invisible.",10,3){
            {manaCost[1]=0;cooldown[1]=20;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§7Infrared Manipulation: passive — attack from behind for ×2 damage."));
                return true;}
        });
    }

    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        boolean invis=component.isToggleActive("invisible");
        int lv=component.getQuirkLevel();
        if(invis){
            component.setToggle("invisible",false);
            player.removeEffect(MobEffects.INVISIBILITY);
            SoundUtil.invisActivate(player);
            component.setCooldown("primary",(int)(CD[lv]*net.samplecraft.superwars.config.SuperwarsConfig.get().cooldownMultiplier));
        }else{
            if(!checkCooldown(player,component))return false;
            component.setToggle("invisible",true);
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,Integer.MAX_VALUE,0,false,false));
            SoundUtil.invisActivate(player);
        }
        return true;
    }

    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        if(!component.isToggleActive("invisible"))return;
        int lv=component.getQuirkLevel();
        if(lv>=10)return;// free at max
        ManaComponent mana=ManaComponent.get(player);
        if(mana==null||!mana.consumeRaw(MANA_PER_S[lv]/20f)){
            component.setToggle("invisible",false);
            player.removeEffect(MobEffects.INVISIBILITY);
        }
    }

    @Override public void applyPassive(ServerPlayer player,QuirkComponent component){
        // -3 block mob detection via attribute (follow range)
        var attr=player.getAttribute(Attributes.FOLLOW_RANGE);
        // We lower the player's follow range (not very meaningful server-side)
        // Better: handled in mixin; note attribute here for reference
    }
    @Override public void removePassive(ServerPlayer player,QuirkComponent component){
        component.setToggle("invisible",false);
        player.removeEffect(MobEffects.INVISIBILITY);
    }
}
