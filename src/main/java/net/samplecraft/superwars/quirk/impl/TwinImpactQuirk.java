package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;
public class TwinImpactQuirk extends Quirk {
    private int comboCounter=0;
    public TwinImpactQuirk(){super("twin_impact","Twin Impact",QuirkTier.EMITTER);
    float[]d={0,5f,5.5f,6f,6.5f,7.5f,8f,8.5f,9f,9.5f,10f};float[]d2={0,8f,8.8f,9.6f,10.4f,12f,12.9f,13.9f,15f,16.2f,17.5f};
    float[]m={0,22f,21f,20f,19f,18f,17f,16f,15f,14f,12f};int[]c={0,160,155,150,145,140,130,120,110,105,100};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("echoing_strike","Echoing Strike","Long-range: hit, then echo back for double.",4,0){
        {damage[1]=7;damage[2]=9;damage[3]=11;manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=220;cooldown[2]=190;cooldown[3]=160;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle();
            CombatUtil.getEntitiesInCone((ServerLevel)p.level(),p.getEyePosition(),look,10,5,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
            c.setActiveData("echo_ticks",10);c.setActiveData("echo_origin",p.position());c.setActiveData("echo_dmg",getScaledDamage(l)*1.5f);
            ParticleUtil.beam((ServerLevel)p.level(),p.getEyePosition(),p.getEyePosition().add(look.scale(10)),0.4,ParticleUtil.dust(1f,1f,1f,1.5f));
            SoundUtil.twinImpactFirst((ServerLevel)p.level(),p.position());setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("ground_tremor","Ground Tremor","Two expanding shockwaves: 7 then 10 hearts.",6,1){
        {damage[1]=7;damage[2]=9;damage[3]=11;manaCost[1]=26;manaCost[2]=23;manaCost[3]=20;cooldown[1]=280;cooldown[2]=240;cooldown[3]=200;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();
            CombatUtil.getEntitiesInRadius(w,p.position(),3,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
            ParticleUtil.ring(w,p.position(),3,20,ParticleUtil.dust(1f,1f,1f,1.5f),0.1);
            c.setActiveData("tremor2_ticks",10);c.setActiveData("tremor2_dmg",getScaledDamage(l)*1.4f);
            SoundUtil.twinImpactFirst(w,p.position());setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("twin_cannon","Twin Cannon","Two energy bolts 0.5s apart: 8 then 12 hearts.",8,2){
        {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=30;manaCost[2]=27;manaCost[3]=24;cooldown[1]=320;cooldown[2]=280;cooldown[3]=240;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle();
            CombatUtil.getEntitiesInCone((ServerLevel)p.level(),p.getEyePosition(),look,12,5,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
            c.setActiveData("bolt2_ticks",10);c.setActiveData("bolt2_dmg",getScaledDamage(l)*1.5f);c.setActiveData("bolt2_dir",look);
            ParticleUtil.beam((ServerLevel)p.level(),p.getEyePosition(),p.getEyePosition().add(look.scale(12)),0.4,ParticleUtil.dust(1f,1f,0.5f,1.5f));
            SoundUtil.twinImpactFirst((ServerLevel)p.level(),p.position());setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("infinite_impact","Infinite Impact","Cascade: 3 hits growing by 4 hearts each — up to 30 hearts total.",10,3){
        {damage[1]=5;damage[2]=6;damage[3]=7;manaCost[1]=45;manaCost[2]=40;manaCost[3]=35;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 look=p.getLookAngle();float base=getScaledDamage(l);
            for(int i=0;i<3;i++){final int fi=i;float dmg=base+fi*4;
                CombatUtil.getEntitiesInCone((ServerLevel)p.level(),p.getEyePosition(),look,8+fi*2,10,p).forEach(e->CombatUtil.dealDamage(e,p,dmg));}
            ParticleUtil.cone((ServerLevel)p.level(),p.getEyePosition(),look,12,10,50,ParticleUtil.dust(1f,1f,1f,2f));
            SoundUtil.twinImpactSecond((ServerLevel)p.level(),p.position());setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();Vec3 look=player.getLookAngle();
        CombatUtil.getEntitiesInCone(w,player.getEyePosition(),look,5+lv*0.2,10,player).forEach(e->CombatUtil.dealDamage(e,player,getScaledDamage(lv)));
        ParticleUtil.cone(w,player.getEyePosition(),look,5,10,15,ParticleUtil.dust(1f,1f,1f,1.5f));
        SoundUtil.twinImpactFirst(w,player.position());
        // Schedule second hit
        component.setActiveData("twin_second_ticks",10);component.setActiveData("twin_second_dmg",damageByLevel[lv]*1.6f*net.samplecraft.superwars.config.SuperwarsConfig.get().quirkDamageMultiplier);component.setActiveData("twin_second_look",look);
        setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        Object tst=component.getActiveData("twin_second_ticks");
        if(tst instanceof Integer t&&t>0){component.setActiveData("twin_second_ticks",t-1);
            if(t==1){Vec3 look=(Vec3)component.getActiveData("twin_second_look");float dmg=(float)(double)component.getActiveData("twin_second_dmg");
                CombatUtil.getEntitiesInCone(w,player.getEyePosition(),look,7,15,player).forEach(e->CombatUtil.dealDamage(e,player,dmg));
                for(int r=1;r<=3;r++)ParticleUtil.ring(w,player.position(),r*2,15,ParticleUtil.dust(1f,1f,1f,2f),0.2);
                SoundUtil.twinImpactSecond(w,player.position());}}
        // Echo
        Object et=component.getActiveData("echo_ticks");if(et instanceof Integer t&&t>0){component.setActiveData("echo_ticks",t-1);
            if(t==1){float dmg=(float)(double)component.getActiveData("echo_dmg");
                CombatUtil.getEntitiesInRadius(w,(Vec3)component.getActiveData("echo_origin"),6,player).forEach(e->CombatUtil.dealDamage(e,player,dmg));
                SoundUtil.twinImpactSecond(w,player.position());}}
        // Tremor 2
        Object t2=component.getActiveData("tremor2_ticks");if(t2 instanceof Integer t&&t>0){component.setActiveData("tremor2_ticks",t-1);
            if(t==1){float dmg=(float)(double)component.getActiveData("tremor2_dmg");
                CombatUtil.getEntitiesInRadius(w,player.position(),6,player).forEach(e->CombatUtil.dealDamage(e,player,dmg));
                ParticleUtil.ring(w,player.position(),6,25,ParticleUtil.dust(1f,1f,1f,2f),0.1);SoundUtil.twinImpactSecond(w,player.position());}}
        // Bolt 2
        Object b2=component.getActiveData("bolt2_ticks");if(b2 instanceof Integer t&&t>0){component.setActiveData("bolt2_ticks",t-1);
            if(t==1){Vec3 dir=(Vec3)component.getActiveData("bolt2_dir");float dmg=(float)(double)component.getActiveData("bolt2_dmg");
                CombatUtil.getEntitiesInCone(w,player.getEyePosition(),dir,12,5,player).forEach(e->CombatUtil.dealDamage(e,player,dmg));
                ParticleUtil.beam(w,player.getEyePosition(),player.getEyePosition().add(dir.scale(12)),0.3,ParticleUtil.dust(1f,1f,0.5f,2f));SoundUtil.twinImpactSecond(w,player.position());}}
    }
}