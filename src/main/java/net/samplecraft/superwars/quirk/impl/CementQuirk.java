package net.samplecraft.superwars.quirk.impl;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.*;import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.*;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class CementQuirk extends Quirk {
    public CementQuirk(){super("cement","Cement",QuirkTier.EMITTER);
    float[]d={0,10f,11f,12f,13f,15f,16f,17f,18.5f,20f,22f};float[]m={0,25f,24f,23f,22f,20f,18f,16f,14f,12f,10f};int[]c={0,240,230,220,210,200,190,180,170,160,150};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("cement_tomb","Cement Tomb","Encase one entity in cement for 6s.",4,0){
        {manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,10);
            if(t!=null){CombatUtil.root(t,CombatUtil.scaleCC(6,t instanceof ServerPlayer));CombatUtil.weaken(t,6,2);
                ParticleUtil.sphere((ServerLevel)p.level(),t.position().add(0,1,0),1,20,ParticleUtil.dust(0.7f,0.7f,0.6f,1.5f));}
            SoundUtil.cementMove(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("slide_trap","Slide Trap","Cement slabs slide along ground: 8 hearts.",6,1){
        {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=26;manaCost[2]=23;manaCost[3]=20;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle();look=new Vec3(look.x,0,look.z).normalize();
            CombatUtil.getEntitiesInCone((ServerLevel)p.level(),p.position(),look,10,15,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
            ParticleUtil.cone((ServerLevel)p.level(),p.position(),look,10,15,30,ParticleUtil.dust(0.7f,0.7f,0.6f,1.5f));
            SoundUtil.cementMove(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("fortress","Fortress","Enclose area in cement walls (5×5×4).",8,2){
        {manaCost[1]=35;manaCost[2]=31;manaCost[3]=27;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();Vec3 center=p.getEyePosition().add(p.getLookAngle().scale(8));
            // Place cement walls around center
            for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)for(int y=0;y<4;y++){
                if(Math.abs(x)==3||Math.abs(z)==3){BlockPos bp=net.minecraft.core.BlockPos.containing(center.x+x,center.y+y,center.z+z);
                    if(w.getBlockState(bp).isAir())w.setBlock(bp,Blocks.SMOOTH_STONE.defaultBlockState(), 3);}}
            SoundUtil.cementMove(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("avalanche","Avalanche","8 massive cement blocks drop: 10 hearts each on hit.",10,3){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=45;manaCost[2]=40;manaCost[3]=35;cooldown[1]=800;cooldown[2]=720;cooldown[3]=640;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();Vec3 center=p.position().add(p.getLookAngle().scale(10));
            for(int i=0;i<8;i++){double a=Math.random()*2*Math.PI;double r=Math.random()*5;
                Vec3 dropPos=center.add(Math.cos(a)*r,0,Math.sin(a)*r);
                CombatUtil.getEntitiesInRadius(w,dropPos,1.5,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
                ParticleUtil.burst(w,dropPos.add(0, 1, 0),15,ParticleUtil.dust(0.7f,0.7f,0.6f,1.5f),0.3);}
            SoundUtil.cementMove(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();Vec3 look=player.getLookAngle();
        // Dual cement fist smash
        for(int i=-1;i<=1;i+=2){Vec3 side=new Vec3(-look.z*i*0.5,0,look.x*i*0.5);Vec3 fistEnd=player.getEyePosition().add(look.scale(6+lv*0.5)).add(side);
            CombatUtil.getEntitiesInRadius(w,fistEnd,2,player).forEach(e->{CombatUtil.dealDamage(e,player,getScaledDamage(lv));CombatUtil.knockback(e,fistEnd,2);});
            ParticleUtil.sphere(w,fistEnd,2,15,ParticleUtil.dust(0.7f,0.7f,0.6f,1.5f));}
        SoundUtil.cementMove(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){if(player.tickCount%15==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.7f,0.7f,0.6f,0.6f),2);}
}