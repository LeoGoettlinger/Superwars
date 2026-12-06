package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class RazorSharpQuirk extends Quirk {
    public RazorSharpQuirk(){super("razor_sharp","Razor Sharp",QuirkTier.MUTATION);
    float[]d={0,6f,6.6f,7.2f,7.8f,9f,9.7f,10.5f,11.4f,12.3f,13.3f};float[]m={0,20f,19f,18f,17f,16f,15f,14f,13f,12f,10f};int[]c={0,240,230,220,210,200,190,180,170,160,150};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("sickle_throw","Sickle Throw","Boomerang sickle: 9 hearts out + 6 hearts return.",4,0){
        {damage[1]=9;damage[2]=11;damage[3]=13;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=260;cooldown[2]=220;cooldown[3]=180;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
            CombatUtil.getEntitiesInCone(w,p.getEyePosition(),look,12,5,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
            CombatUtil.getEntitiesInRadius(w,p.position(),4,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)*0.7f));
            ParticleUtil.beam(w,p.getEyePosition(),p.getEyePosition().add(look.scale(12)),0.3,ParticleUtil.dust(0.3f,0.8f,0.3f,1.5f));
            SoundUtil.bladeSlash(w,p.position());setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("blade_storm","Blade Storm","5 rapid slashes in 1.5s: 4 hearts each.",6,1){
        {damage[1]=4;damage[2]=5;damage[3]=6;manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("blade_storm_hits",5);c.setActiveData("blade_storm_ticks",30);c.setActiveData("blade_storm_dmg",getScaledDamage(l));
            SoundUtil.bladeExtend(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("mantis_strike","Mantis Strike","Leap 4 blocks + downward double-blade: 14 hearts + bleeding.",8,2){
        {damage[1]=14;damage[2]=16;damage[3]=18;manaCost[1]=32;manaCost[2]=28;manaCost[3]=25;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            p.setDeltaMovement(p.getLookAngle().scale(1.2).add(0,0.8,0));p.syncVelocity=true;
            c.setActiveData("mantis_pending",true);c.setActiveData("mantis_dmg",getScaledDamage(l));
            SoundUtil.bladeExtend(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("reaping_cross","Reaping Cross","X-pattern slashes: 12 hearts per slash (2 directions).",10,3){
        {damage[1]=12;damage[2]=14;damage[3]=16;manaCost[1]=40;manaCost[2]=36;manaCost[3]=32;cooldown[1]=500;cooldown[2]=450;cooldown[3]=400;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
            double[]angles={-0.785,0.785};
            for(double a:angles){Vec3 dir=new Vec3(look.x*Math.cos(a)-look.z*Math.sin(a),look.y,look.x*Math.sin(a)+look.z*Math.cos(a));
                CombatUtil.getEntitiesInCone(w,p.position(),dir,5,15,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
                ParticleUtil.cone(w,p.position(),dir,5,15,20,ParticleUtil.dust(0.3f,0.8f,0.3f,1.5f));}
            SoundUtil.bladeSlash(w,p.position());setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        component.setActiveData("blade_active_ticks",120+lv*10);component.setActiveData("blade_bonus_dmg",getScaledDamage(lv));
        ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.3f,0.8f,0.3f,1.5f),20);
        SoundUtil.bladeExtend(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        Object bat=component.getActiveData("blade_active_ticks");
        if(bat instanceof Integer t&&t>0){component.setActiveData("blade_active_ticks",t-1);if(player.tickCount%6==0)ParticleUtil.playerAura(w,player,ParticleUtil.dust(0.3f,0.8f,0.3f,1f),2);}
        Object bst=component.getActiveData("blade_storm_ticks");Object bsh=component.getActiveData("blade_storm_hits");
        if(bst instanceof Integer t&&t>0&&bsh instanceof Integer hits&&hits>0){component.setActiveData("blade_storm_ticks",t-1);
            if(t%6==0){float dmg=(float)(double)component.getActiveData("blade_storm_dmg");
                CombatUtil.getEntitiesInCone(w,player.getEyePosition(),player.getLookAngle(),4,15,player).stream().findFirst().ifPresent(e->CombatUtil.dealDamage(e,player,dmg));
                component.setActiveData("blade_storm_hits",hits-1);
                ParticleUtil.cone(w,player.getEyePosition(),player.getLookAngle(),4,15,10,ParticleUtil.dust(0.3f,0.8f,0.3f,1.2f));SoundUtil.bladeSlash(w,player.position());}}
        Object mp=component.getActiveData("mantis_pending");
        if(mp instanceof Boolean b&&b&&player.onGround()){
            float dmg=(float)(double)component.getActiveData("mantis_dmg");
            CombatUtil.getEntitiesInRadius(w,player.position(),3,player).forEach(e->CombatUtil.dealDamage(e,player,dmg));
            ParticleUtil.shockwave(w,player.position(),3,2,ParticleUtil.dust(0.3f,0.8f,0.3f,1.5f));SoundUtil.bladeSlash(w,player.position());
            component.clearActiveData("mantis_pending");}
        // Passive bleeding
        if(player.tickCount%15==0)ParticleUtil.playerAura(w,player,ParticleUtil.dust(0.3f,0.8f,0.3f,0.6f),1);
    }
}