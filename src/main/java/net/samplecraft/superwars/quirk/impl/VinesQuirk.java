package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.effect.MobEffects;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;
import net.samplecraft.superwars.component.QuirkComponent;import net.samplecraft.superwars.quirk.base.Quirk;import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;import net.samplecraft.superwars.util.ParticleUtil;import net.samplecraft.superwars.util.SoundUtil;
public class VinesQuirk extends Quirk {
    public VinesQuirk(){super("vines","Vines",QuirkTier.EMITTER);
    float[]d={0,3f,3.3f,3.6f,3.9f,4.5f,4.9f,5.3f,5.8f,6.2f,7f};float[]m={0,20f,19f,18f,17f,16f,15f,14f,13f,12f,10f};int[]c={0,200,195,190,180,175,165,155,145,135,125};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("thorn_shield","Thorn Shield","Next 3 melee hits reflect 4 hearts back.",4,0){
        {damage[1]=4;damage[2]=5;damage[3]=6;manaCost[1]=20;manaCost[2]=18;manaCost[3]=16;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("thorn_charges",3);c.setActiveData("thorn_dmg",getScaledDamage(l));
            ParticleUtil.playerAura((ServerLevel)p.level(),p,ParticleUtil.dust(0.2f,0.7f,0.2f,1.5f),20);
            SoundUtil.vinesGrow(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("vine_whip","Vine Whip","Long-range vine (18 blocks): 6 hearts + 5s root.",6,1){
        {damage[1]=6;damage[2]=8;damage[3]=10;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=260;cooldown[2]=220;cooldown[3]=180;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,18);
            if(t!=null){CombatUtil.dealDamage(t,p,getScaledDamage(l));CombatUtil.root(t,CombatUtil.scaleCC(5,t instanceof ServerPlayer));}
            ParticleUtil.beam((ServerLevel)p.level(),p.position().add(0,1,0),t!=null?t.position().add(0,1,0):p.getEyePosition().add(p.getLookAngle().scale(18)),0.3,ParticleUtil.dust(0.2f,0.7f,0.2f,1.2f));
            SoundUtil.vinesGrow(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("briar_wall","Briar Wall","6×3 thorny wall in front: 8 hearts to entities passing through.",8,2){
        {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var look=p.getLookAngle();var front=p.position().add(look.scale(3));
            c.setActiveData("briar_wall_ticks",240);c.setActiveData("briar_wall_pos",front);c.setActiveData("briar_wall_dmg",getScaledDamage(l));
            ParticleUtil.cone((ServerLevel)p.level(),p.position(),look,4,30,30,ParticleUtil.dust(0.2f,0.7f,0.2f,1.5f));
            SoundUtil.vinesGrow(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("garden_of_thorns","Garden of Thorns","10-block radius ground vines: 2 hearts/s for 8s.",10,3){
        {damage[1]=2;damage[2]=2.5f;damage[3]=3;manaCost[1]=40;manaCost[2]=36;manaCost[3]=32;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("garden_ticks",160);c.setActiveData("garden_dps",getScaledDamage(l));
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),10,60,ParticleUtil.dust(0.2f,0.7f,0.2f,1.2f));
            SoundUtil.vinesGrow(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();double r=5+lv*0.3;
        CombatUtil.getEntitiesInRadius(w,player.position(),r,player).forEach(e->{CombatUtil.dealDamage(e,player,getScaledDamage(lv));CombatUtil.root(e,CombatUtil.scaleCC(4,e instanceof ServerPlayer));CombatUtil.applyEffect(e, MobEffects.POISON,2,0);});
        ParticleUtil.sphere(w,player.position(),r,40,ParticleUtil.dust(0.2f,0.7f,0.2f,1.2f));
        SoundUtil.vinesGrow(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        Object gt=component.getActiveData("garden_ticks");
        if(gt instanceof Integer t&&t>0){component.setActiveData("garden_ticks",t-1);
            if(t%20==0){float dps=(float)(double)component.getActiveData("garden_dps");
                CombatUtil.getEntitiesInRadius(w,player.position(),10,player).forEach(e->CombatUtil.dealDamage(e,player,dps));}
            if(player.tickCount%6==0)ParticleUtil.ring(w,player.position(),5+((160-t)/20),10,ParticleUtil.dust(0.2f,0.7f,0.2f,0.8f),0.05);}
        Object bwt=component.getActiveData("briar_wall_ticks");
        if(bwt instanceof Integer t&&t>0){component.setActiveData("briar_wall_ticks",t-1);
            Object pos=component.getActiveData("briar_wall_pos");
            if(pos instanceof net.minecraft.world.phys.Vec3 bpos&&player.tickCount%5==0){
                float dmg=(float)(double)component.getActiveData("briar_wall_dmg");
                CombatUtil.getEntitiesInRadius(w,bpos,3,player).forEach(e->{CombatUtil.dealDamage(e,player,dmg/20f);CombatUtil.poison(e,2,0);});
                ParticleUtil.sphere(w,bpos,2,8,ParticleUtil.dust(0.2f,0.7f,0.2f,0.8f));}}
    }
}