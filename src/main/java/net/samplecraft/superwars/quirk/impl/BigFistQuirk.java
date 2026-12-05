package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.LivingEntity;import net.minecraft.world.effect.MobEffects;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.QuirkComponent;import net.samplecraft.superwars.quirk.base.Quirk;import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;import net.samplecraft.superwars.util.ParticleUtil;import net.samplecraft.superwars.util.SoundUtil;import java.util.List;
public class BigFistQuirk extends Quirk {
    private static final float[]DMG={0,8f,8.8f,9.6f,10.4f,12f,12.9f,13.9f,15f,16.2f,17.5f};
    private static final float[]MANA={0,18f,17f,16f,15f,14f,13f,12f,11f,10f,8f};
    private static final int[]CD={0,140,135,130,125,120,115,110,105,100,95};
    public BigFistQuirk(){super("big_fist","Big Fist",QuirkTier.MUTATION);
    for(int i=1;i<=10;i++){damageByLevel[i]=DMG[i];manaCostByLevel[i]=MANA[i];cooldownByLevel[i]=CD[i];}
    addSubAbility(new SubAbility("double_chop","Double Chop","Both fists slam: 10 hearts, 1.5s stun.",4,0){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=240;cooldown[2]=200;cooldown[3]=160;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),4,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.root(e,CombatUtil.scaleCC(2,e instanceof ServerPlayer));});
            ParticleUtil.shockwave((ServerLevel)p.level(),p.position(),4,3,ParticleUtil.dust(1f,0.5f,0.5f,1.5f));
            SoundUtil.bigFistSmash((ServerLevel)p.level(),p.position());setCooldown(c,l);return true;}
    });
    addSubAbility(new SubAbility("giant_sweep","Giant Sweep","Horizontal sweep: 7 hearts in 180° arc.",6,1){
        {damage[1]=7;damage[2]=9;damage[3]=11;manaCost[1]=24;manaCost[2]=22;manaCost[3]=20;cooldown[1]=260;cooldown[2]=220;cooldown[3]=180;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle();look=new Vec3(look.x,0,look.z).normalize();
            CombatUtil.getEntitiesInCone((ServerLevel)p.level(),p.position(),look,6,90,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
            ParticleUtil.cone((ServerLevel)p.level(),p.position(),look,6,90,40,ParticleUtil.dust(1f,0.5f,0.5f,1.5f));
            SoundUtil.bigFistSmash((ServerLevel)p.level(),p.position());setCooldown(c,l);return true;}
    });
    addSubAbility(new SubAbility("ground_pound","Ground Pound","Leap up 3 blocks, crash down: 12 hearts in 5-block radius.",8,2){
        {damage[1]=12;damage[2]=14;damage[3]=16;manaCost[1]=30;manaCost[2]=27;manaCost[3]=24;cooldown[1]=320;cooldown[2]=280;cooldown[3]=240;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            p.setDeltaMovement(0,1.2,0);p.syncVelocity=true;c.setActiveData("gpound_ticks",20);c.setActiveData("gpound_dmg",getScaledDamage(l));
            SoundUtil.bigFistSmash((ServerLevel)p.level(),p.position());setCooldown(c,l);return true;}
    });
    addSubAbility(new SubAbility("titanic_clap","Titanic Clap","Clap shockwave: 8 hearts in 8-block radius, all launched.",10,3){
        {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=40;manaCost[2]=36;manaCost[3]=32;cooldown[1]=500;cooldown[2]=450;cooldown[3]=400;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();
            CombatUtil.getEntitiesInRadius(w,p.position(),8,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.knockback(e,p.position(),3);});
            for(int r=1;r<=4;r++)ParticleUtil.ring(w,p.position(),r*2,20,ParticleUtil.dust(1f,0.5f,0.5f,1.5f),0.1);
            SoundUtil.bigFistSmash(w,p.position());setCooldown(c,l);return true;}
    });}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        LivingEntity t=CombatUtil.getLookedAtEntity(player,5+lv*0.2);
        if(t!=null){CombatUtil.dealDamage(t,player,getScaledDamage(lv));CombatUtil.knockback(t,player.position(),2+lv*0.3);}
        ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(1f,0.5f,0.5f,1.5f),15);
        SoundUtil.bigFistSmash((ServerLevel)player.level(),player.position());setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        Object gpt=component.getActiveData("gpound_ticks");
        if(gpt instanceof Integer t&&t>0){component.setActiveData("gpound_ticks",t-1);
            if(t==1&&player.onGround()){float dmg=(float)(double)component.getActiveData("gpound_dmg");
                CombatUtil.getEntitiesInRadius((ServerLevel)player.level(),player.position(),5,player).forEach(e->{CombatUtil.dealDamage(e,player,dmg);CombatUtil.knockback(e,player.position(),2);});
                ParticleUtil.shockwave((ServerLevel)player.level(),player.position(),5,4,ParticleUtil.dust(1f,0.5f,0.5f,1.5f));
                SoundUtil.bigFistSmash((ServerLevel)player.level(),player.position());}}
    }
}
