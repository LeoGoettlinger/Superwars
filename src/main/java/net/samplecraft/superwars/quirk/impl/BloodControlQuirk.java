package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class BloodControlQuirk extends Quirk {
    public BloodControlQuirk(){super("blood_control","Blood Control",QuirkTier.EMITTER);
    float[]d={0,9f,9.9f,10.8f,11.7f,13.5f,14.6f,15.7f,17f,18.4f,20f};float[]m={0,20f,19f,18f,17f,16f,15f,14f,13f,12f,10f};int[]c={0,200,195,190,180,175,165,155,145,135,125};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("blood_tendril","Blood Tendril","Blood whip (12 blocks): wraps target 5s, 2 hearts/s thorns.",4,0){
        {damage[1]=2;damage[2]=2.5f;damage[3]=3;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=240;cooldown[2]=200;cooldown[3]=160;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,12);
            if(t!=null){CombatUtil.root(t,CombatUtil.scaleCC(5,t instanceof ServerPlayer));
                c.setActiveData("tendril_target",t.getUUID());c.setActiveData("tendril_ticks",100+(l-1)*20);c.setActiveData("tendril_dps",getScaledDamage(l));
                ParticleUtil.beam((ServerLevel)p.level(),p.position().add(0,1,0),t.position().add(0,1,0),0.3,ParticleUtil.dust(0.8f,0f,0f,1.2f));}
            SoundUtil.bloodControl(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("crystalline_rain","Crystalline Rain","Blood crystal shards shower: 5 hearts in 6-block radius.",6,1){
        {damage[1]=5;damage[2]=6;damage[3]=7;manaCost[1]=26;manaCost[2]=23;manaCost[3]=20;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),6,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),6,50,ParticleUtil.dust(0.8f,0f,0f,1.5f));
            SoundUtil.bloodControl(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("bloodstorm","Bloodstorm","Swirling blood storm: 3 hearts/s to all within 4 blocks for 5s.",8,2){
        {damage[1]=3;damage[2]=4;damage[3]=5;manaCost[1]=30;manaCost[2]=27;manaCost[3]=24;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("bloodstorm_ticks",100+(l-1)*20);c.setActiveData("bloodstorm_dps",getScaledDamage(l));
            SoundUtil.bloodControl(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("sanguine_eruption","Sanguine Eruption","ULTIMATE: 20 hearts to all within 6 blocks.",10,3){
        {damage[1]=20;damage[2]=24;damage[3]=28;manaCost[1]=55;manaCost[2]=50;manaCost[3]=45;cooldown[1]=800;cooldown[2]=720;cooldown[3]=640;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            // Sacrifice 5 HP
            p.setHealth(Math.max(1,p.getHealth()-10));
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),6,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.knockback(e,p.position(),2);});
            for(int r=1;r<=4;r++)ParticleUtil.ring((ServerLevel)p.level(),p.position(),r*1.5,20,ParticleUtil.dust(0.8f,0f,0f,2f),0.1);
            SoundUtil.bloodControl(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        // Cost 2 HP additionally
        player.setHealth(Math.max(1,player.getHealth()-(lv<10?4:0)));
        // Create blood blade or shield mode
        String mode=(String)component.getActiveData("blood_mode");if(mode==null)mode="blade";
        if("blade".equals(mode)){
            var t=CombatUtil.getLookedAtEntity(player,5+lv*0.3);
            if(t!=null){CombatUtil.dealDamage(t,player,getScaledDamage(lv));CombatUtil.applyEffect(t, MobEffects.WITHER,3,0);}
            ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.8f,0f,0f,1.5f),20);}
        else{player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,200+(lv*10),3,false,true));
            ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.8f,0f,0f,1.5f),15);}
        component.setActiveData("blood_mode","blade".equals(mode)?"shield":"blade");
        SoundUtil.bloodControl(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        player.setHealth(Math.min(player.getMaxHealth(),player.getHealth()+0.5f/20f)); // HP regen
        Object tt=component.getActiveData("tendril_ticks");
        if(tt instanceof Integer t&&t>0){component.setActiveData("tendril_ticks",t-1);
            if(t%20==0){Object uid=component.getActiveData("tendril_target");if(uid instanceof UUID id){var e=w.getEntity(id);if(e instanceof LivingEntity le){CombatUtil.dealDamage(le,player,(float)(double)component.getActiveData("tendril_dps"));}}}}
        Object bst=component.getActiveData("bloodstorm_ticks");
        if(bst instanceof Integer t&&t>0){component.setActiveData("bloodstorm_ticks",t-1);
            if(t%20==0){float dps=(float)(double)component.getActiveData("bloodstorm_dps");CombatUtil.getEntitiesInRadius(w,player.position(),4,player).forEach(e->CombatUtil.dealDamage(e,player,dps));}
            if(player.tickCount%4==0)ParticleUtil.ring(w,player.position(),3,12,ParticleUtil.dust(0.8f,0f,0f,1.2f),0.5);}
        if(player.tickCount%15==0)ParticleUtil.playerAura(w,player,ParticleUtil.dust(0.8f,0f,0f,0.6f),2);}
}