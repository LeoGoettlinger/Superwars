package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;
import net.samplecraft.superwars.util.SoundUtil;
import java.util.List;

/** Quirk: Dupli-Arms (Mezo Shoji) */
public class DupliArmsQuirk extends Quirk {
    private static final float[]DMG={0,5f,5.5f,6f,6.5f,7.5f,8f,8.5f,9f,9.5f,10f};
    private static final float[]MANA={0,20f,19f,18f,17f,16f,15f,14f,13f,12f,10f};
    private static final int[]CD={0,140,135,130,125,120,115,110,105,100,95};

    public DupliArmsQuirk(){
        super("dupli_arms","Dupli-Arms",QuirkTier.MUTATION);
        for(int i=1;i<=10;i++){damageByLevel[i]=DMG[i];manaCostByLevel[i]=MANA[i];cooldownByLevel[i]=CD[i];}

        addSubAbility(new SubAbility("echo_eardrums","Echo Eardrums","Detects all mobs within 25 blocks for 10s.",4,0){
            {manaCost[1]=15;manaCost[2]=13;manaCost[3]=10;cooldown[1]=200;cooldown[2]=170;cooldown[3]=140;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                // Reveal: apply Glowing effect to all nearby entities
                ServerLevel w=(ServerLevel)p.level();
                int dur=200+(l-1)*40;
                CombatUtil.getEntitiesInRadius(w,p.position(),25+l*2,p).forEach(e->e.addEffect(new MobEffectInstance(MobEffects.GLOWING,dur,0,false,true)));
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§7Echo scan active — "+CombatUtil.getEntitiesInRadius(w,p.position(),25+l*2,p).size()+" entities detected."));
                SoundUtil.tentacleStrike(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("tentacle_wrap","Tentacle Wrap","Grab one entity: immobilised 3s while moving.",6,1){
            {damage[1]=2;damage[2]=3;damage[3]=4;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=240;cooldown[2]=200;cooldown[3]=160;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                LivingEntity t=CombatUtil.getLookedAtEntity(p,6);
                if(t!=null){CombatUtil.root(t,CombatUtil.scaleCC(3,t instanceof ServerPlayer));CombatUtil.dealDamage(t,p,getScaledDamage(l));
                    ParticleUtil.sphere((ServerLevel)p.level(),t.position().add(0,1,0),1,15,ParticleUtil.dust(0.8f,0.7f,0.6f,1.2f));}
                SoundUtil.tentacleStrike(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("multi_decoy","Multi-Decoy","Creates a sensory decoy 10 blocks away to redirect mobs for 6s.",8,2){
            {manaCost[1]=20;manaCost[2]=18;manaCost[3]=15;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                Vec3 look=p.getLookAngle();Vec3 decoyPos=p.position().add(look.scale(10));
                // Spawn particles at decoy to attract mobs
                ServerLevel w=(ServerLevel)p.level();
                c.setActiveData("decoy_ticks",120+(l-1)*20);c.setActiveData("decoy_pos",decoyPos);
                ParticleUtil.sphere(w,decoyPos.add(0, 1, 0),1,20,ParticleUtil.dust(0.8f,0.7f,0.6f,1.5f));
                SoundUtil.tentacleStrike(p);setCooldown(c,l);return true;}
        });
        addSubAbility(new SubAbility("hydra_strike","Hydra Strike","4 tentacle-arms: 8 hearts each in all directions.",10,3){
            {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=40;manaCost[2]=36;manaCost[3]=32;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();
                for(int i=0;i<4;i++){
                    double angle=Math.PI/2*i;
                    Vec3 dir=new Vec3(Math.cos(angle),0,Math.sin(angle));
                    List<LivingEntity> hits=CombatUtil.getEntitiesInCone(w,p.position(),dir,6,20,p);
                    hits.forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
                    ParticleUtil.cone(w,p.position(),dir,6,20,15,ParticleUtil.dust(0.8f,0.7f,0.6f,1.2f));
                }
                SoundUtil.tentacleStrike(p);setCooldown(c,l);return true;}
        });
    }

    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;
        int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();Vec3 look=player.getLookAngle();
        // Twin-maw strike in wide arc
        List<LivingEntity> hits=CombatUtil.getEntitiesInCone(w,player.position(),look,5+lv*0.2,40,player);
        float dmg=getScaledDamage(lv);
        hits.forEach(e->CombatUtil.dealDamage(e,player,dmg));
        ParticleUtil.cone(w,player.position(),look,5+lv*0.2,40,30,ParticleUtil.dust(0.8f,0.7f,0.6f,1.2f));
        SoundUtil.tentacleStrike(player);setCooldown(component,lv);return true;
    }

    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        // Night vision passive
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,300,0,false,false));
        // Decoy tick
        Object decoyTicks=component.getActiveData("decoy_ticks");
        if(decoyTicks instanceof Integer t&&t>0){
            component.setActiveData("decoy_ticks",t-1);
            Object decoyPos=component.getActiveData("decoy_pos");
            if(decoyPos instanceof Vec3 pos&&player.tickCount%5==0)
                ParticleUtil.sphere((ServerLevel)player.level(),pos.add(0, 1, 0),0.5,5,ParticleUtil.dust(0.8f,0.7f,0.6f,0.8f));
        }
    }
}
