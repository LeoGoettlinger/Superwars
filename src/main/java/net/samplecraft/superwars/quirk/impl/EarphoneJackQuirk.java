package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.LivingEntity; import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes; import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel; import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.QuirkComponent; import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility; import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil; import java.util.List;
/** Quirk: Earphone Jack (Kyoka Jiro) */
public class EarphoneJackQuirk extends Quirk {
    public EarphoneJackQuirk(){super("earphone_jack","Earphone Jack",QuirkTier.MUTATION);
    float[]dmg={0,5,5.5f,6f,6.5f,7.5f,8f,8.5f,9f,9.5f,10f};float[]mana={0,20,19,18,17,16,15,14,13,12,10};int[]cd={0,200,195,190,180,170,160,150,140,130,120};
    for(int i=1;i<=10;i++){damageByLevel[i]=dmg[i];manaCostByLevel[i]=mana[i];cooldownByLevel[i]=cd[i];}
    addSubAbility(new SubAbility("heartbeat_screech","Heartbeat Screech","Direct sonic: 8 hearts + Blindness 2s.",4,0){
        {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=220;cooldown[2]=190;cooldown[3]=160;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            LivingEntity t=CombatUtil.getLookedAtEntity(p,12);
            if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.blind(t,CombatUtil.scaleCC(2,t instanceof ServerPlayer));}
            ParticleUtil.ring((ServerLevel)p.level(),p.position(),3,20,ParticleUtil.dust(0.4f,0.5f,1f,1.2f),0.5);
            setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("vibro_barrier","Vibro Barrier","Sonic shield deflects projectiles for 4s.",6,1){
        {manaCost[1]=25;manaCost[2]=22;manaCost[3]=20;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("vibro_barrier_ticks",80+(l-1)*10);
            for(int i=1;i<=3;i++)ParticleUtil.ring((ServerLevel)p.level(),p.position(),i,12,ParticleUtil.dust(0.4f,0.5f,1f,1f),0.5);
            setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("amp_stomp","Amp Stomp","Ground plug: 10 hearts in 8-block radius + 2s stun.",8,2){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=32;manaCost[2]=28;manaCost[3]=25;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();
            CombatUtil.getEntitiesInRadius(w,p.position(),8,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.root(e,CombatUtil.scaleCC(2,e instanceof ServerPlayer));});
            ParticleUtil.shockwave(w,p.position(),8,4,ParticleUtil.dust(0.4f,0.5f,1f,1.5f));
            setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("fortissimo","Fortissimo","10-block sweep: 12 hearts, knockback, shatters glass.",10,3){
        {damage[1]=12;damage[2]=14;damage[3]=16;manaCost[1]=40;manaCost[2]=36;manaCost[3]=32;cooldown[1]=500;cooldown[2]=450;cooldown[3]=400;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
            CombatUtil.getEntitiesInCone(w,p.getEyePosition(),look,10,25,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.knockback(e,p.position(),2.5);CombatUtil.nausea(e,3);});
            ParticleUtil.cone(w,p.getEyePosition(),look,10,25,60,ParticleUtil.dust(0.4f,0.5f,1f,1.5f));
            setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();
        if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();
        CombatUtil.getEntitiesInRadius(w,player.position(),6+lv*0.4,player).forEach(e->{CombatUtil.dealDamage(e,player,getScaledDamage(lv));CombatUtil.knockback(e,player.position(),1.5);if(lv>=10)CombatUtil.nausea(e,3);});
        ParticleUtil.shockwave(w,player.position(),6+lv*0.4,3,ParticleUtil.dust(0.4f,0.5f,1f,1.2f));
        setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        Object bt=component.getActiveData("vibro_barrier_ticks");
        if(bt instanceof Integer t&&t>0){component.setActiveData("vibro_barrier_ticks",t-1);if(player.tickCount%10==0)ParticleUtil.ring((ServerLevel)player.level(),player.position(),2.5,10,ParticleUtil.dust(0.4f,0.5f,1f,0.8f),0.5);}}}
