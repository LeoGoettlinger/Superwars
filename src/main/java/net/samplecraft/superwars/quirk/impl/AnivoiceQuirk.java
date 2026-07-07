package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;

import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;
import net.samplecraft.superwars.util.SoundUtil;

import java.util.List;

/** Quirk: Anivoice (Koji Koda) */
public class AnivoiceQuirk extends Quirk {
    private static final float[]MANA={0,15f,14f,13f,12f,11f,10f,9f,8f,7f,6f};
    private static final int[]CD={0,400,380,360,340,320,300,280,260,240,220};

    public AnivoiceQuirk(){
        super("anivoice","Anivoice",QuirkTier.SUPPORT);
        for(int i=1;i<=10;i++){manaCostByLevel[i]=MANA[i];cooldownByLevel[i]=CD[i];}

        addSubAbility(new SubAbility("swarm_call","Swarm Call","Summons 12 bats: 2 hearts/s total for 6s.",4,0){
            {damage[1]=2;damage[2]=2.5f;damage[3]=3;manaCost[1]=18;manaCost[2]=16;manaCost[3]=14;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();
                c.setActiveData("swarm_ticks",120+(l-1)*20);c.setActiveData("swarm_dps",getScaledDamage(l));
                for(int i=0;i<4;i++)ParticleUtil.burst(w,p.position().add(0,1.5,0),8,ParticleTypes.POOF,0.4);
                SoundUtil.anivoiceCommand(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("moth_storm","Moth Storm","Insect swarm: Blindness for 4s to nearest target.",6,1){
            {manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();
                CombatUtil.getEntitiesInRadius(w,p.position(),12,p).forEach(e->CombatUtil.blind(e,CombatUtil.scaleCC(4,e instanceof ServerPlayer)));
                ParticleUtil.sphere(w,p.position(),8,40,ParticleTypes.POOF);
                SoundUtil.anivoiceCommand(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("bear_charge","Bear Charge","Summons a bear that charges for 15 hearts.",8,2){
            {damage[1]=15;damage[2]=18;damage[3]=22;manaCost[1]=30;manaCost[2]=27;manaCost[3]=24;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                Entity t=CombatUtil.getLookedAtEntity(p,20);
                if(t instanceof LivingEntity le){
                    CombatUtil.dealDamage(le,p,getScaledDamage(l));
                    ParticleUtil.beam((ServerLevel)p.level(),p.position().add(0,1,0),le.position().add(0,1,0),0.5,ParticleUtil.dust(0.5f,0.3f,0.1f,1.2f));}
                SoundUtil.beastRoar(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("king_of_beasts","King of Beasts","ULTIMATE: Animal battalion fights for 30s.",10,3){
            {manaCost[1]=50;manaCost[2]=45;manaCost[3]=40;cooldown[1]=1200;cooldown[2]=1080;cooldown[3]=960;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                c.setActiveData("beast_army_ticks",600);c.setActiveData("beast_army_dmg",3f+(l-1));
                for(int i=0;i<5;i++)ParticleUtil.burst((ServerLevel)p.level(),p.position().add(0,1,0),20,ParticleTypes.HAPPY_VILLAGER,0.6);
                SoundUtil.beastRoar(p);SoundUtil.anivoiceCommand(p);setCooldown(c,l);return true;}
        });
    }

    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;
        int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();
        double range=15+lv*1;
        // Command all animals in range to attack nearest hostile
        AABB box=player.getBoundingBox().inflate(range);
        List<Animal> animals=w.getEntitiesOfClass(Animal.class,box,a->true);
        for(Animal a:animals){
            a.addEffect(new MobEffectInstance(MobEffects.STRENGTH,400+(lv*20),0,false,true));
        }
        component.setActiveData("animals_active_ticks",400+(lv*20));
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aCommanded §f"+animals.size()+"§a animals!"));
        ParticleUtil.sphere(w,player.position(),range,40,ParticleTypes.HAPPY_VILLAGER);
        SoundUtil.anivoiceCommand(player);setCooldown(component,lv);return true;
    }

    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        // Swarm bat tick
        Object st=component.getActiveData("swarm_ticks");
        if(st instanceof Integer t&&t>0){
            component.setActiveData("swarm_ticks",t-1);
            if(t%20==0){float dps=(float)(double)component.getActiveData("swarm_dps");
                CombatUtil.getEntitiesInRadius(w,player.position(),10,player).stream().filter(e->!(e instanceof Animal)).limit(1)
                    .forEach(e->CombatUtil.dealDamage(e,player,dps));
                ParticleUtil.burst(w,player.position().add(0,2,0),8,ParticleTypes.POOF,0.5);}
        }
        // Beast army tick
        Object bat=component.getActiveData("beast_army_ticks");
        if(bat instanceof Integer t&&t>0){
            component.setActiveData("beast_army_ticks",t-1);
            if(t%20==0){float dmg=(float)(double)component.getActiveData("beast_army_dmg");
                CombatUtil.getEntitiesInRadius(w,player.position(),20,player).stream().filter(e->!(e instanceof Animal)).limit(3)
                    .forEach(e->CombatUtil.dealDamage(e,player,dmg));}
            if(player.tickCount%8==0)ParticleUtil.sphere(w,player.position(),5,10,ParticleTypes.HAPPY_VILLAGER);
        }
    }
}
