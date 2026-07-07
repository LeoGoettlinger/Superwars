package net.samplecraft.superwars.quirk.impl;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.*;import net.minecraft.world.entity.ai.attributes.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class ScalesQuirk extends Quirk {
    private static final Identifier PHYS_RESIST=Identifier.fromNamespaceAndPath("superwars","scales_armor");
    public ScalesQuirk(){super("scales","Scales",QuirkTier.MUTATION);
    for(int i=1;i<=10;i++){damageByLevel[i]=4f+i*0.4f;manaCostByLevel[i]=18f-i;cooldownByLevel[i]=200-i*10;}
    addSubAbility(new SubAbility("scale_fling","Scale Fling","4 razor scales: 4 hearts each, 10-block range.",4,0){
        {damage[1]=4;damage[2]=5;damage[3]=6;manaCost[1]=20;manaCost[2]=18;manaCost[3]=16;cooldown[1]=240;cooldown[2]=200;cooldown[3]=160;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
            for(int i=0;i<4;i++){double sp=(i-1.5)*0.15;Vec3 dir=new Vec3(look.x+sp,look.y,look.z).normalize();
                Vec3 end=p.getEyePosition().add(dir.scale(10));
                CombatUtil.getEntitiesInRadius(w,end,1,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
                ParticleUtil.beam(w,p.getEyePosition(),end,0.4,ParticleUtil.dust(0.2f,0.5f,0.2f,1.5f));}
            SoundUtil.scalesHarden(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("dragon_shell","Dragon Shell","5s invulnerability — cannot move.",6,1){
        {manaCost[1]=35;manaCost[2]=30;manaCost[3]=25;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,100+(l-1)*10,4,false,true));
            p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,100+(l-1)*10,6,false,false));
            ParticleUtil.playerAura((ServerLevel)p.level(),p,ParticleUtil.dust(0.2f,0.5f,0.2f,2f),30);
            SoundUtil.scalesHarden(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("scale_wave","Scale Wave","Spinning scales outward: 7 hearts in 5-block radius.",8,2){
        {damage[1]=7;damage[2]=9;damage[3]=11;manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=320;cooldown[2]=280;cooldown[3]=240;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),5,p).forEach(e->{CombatUtil.dealDamage(e,p,getScaledDamage(l));CombatUtil.knockback(e,p.position(),1.5);});
            for(int r=1;r<=3;r++)ParticleUtil.ring((ServerLevel)p.level(),p.position(),r*1.5,15,ParticleUtil.dust(0.2f,0.5f,0.2f,1.5f),0.1);
            SoundUtil.scalesHarden(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("ancient_drake","Ancient Drake Form","10s partial transform: +60% melee, +30% speed, glowing scales.",10,3){
        {damage[1]=10;damage[2]=12;damage[3]=14;manaCost[1]=45;manaCost[2]=40;manaCost[3]=35;cooldown[1]=800;cooldown[2]=720;cooldown[3]=640;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("drake_ticks",200+(l-1)*20);
            p.addEffect(new MobEffectInstance(MobEffects.STRENGTH,200+(l-1)*20,2,false,true));
            p.addEffect(new MobEffectInstance(MobEffects.SPEED,200+(l-1)*20,1,false,true));
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,200+(l-1)*20,1,false,true));
            for(int r=1;r<=3;r++)ParticleUtil.ring((ServerLevel)p.level(),p.position(),r,15,ParticleUtil.dust(0.2f,0.8f,0.2f,1.5f),0.1);
            SoundUtil.beastRoar(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        int dur=160+lv*10;
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,dur,1,false,true));
        component.setActiveData("spike_shell_ticks",dur);component.setActiveData("spike_shell_dmg",getScaledDamage(lv));
        ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.2f,0.5f,0.2f,1.5f),20);
        SoundUtil.scalesHarden(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        Object sst=component.getActiveData("spike_shell_ticks");
        if(sst instanceof Integer t&&t>0){component.setActiveData("spike_shell_ticks",t-1);
            if(player.tickCount%5==0)ParticleUtil.playerAura(w,player,ParticleUtil.dust(0.2f,0.5f,0.2f,1f),2);
            // Reflect melee
            float rdmg=(float)(double)component.getActiveData("spike_shell_dmg");
            CombatUtil.getEntitiesInRadius(w,player.position(),1.5,player).forEach(e->CombatUtil.dealDamage(e,player,rdmg*0.5f));}
        Object dt=component.getActiveData("drake_ticks");
        if(dt instanceof Integer t&&t>0){component.setActiveData("drake_ticks",t-1);if(player.tickCount%6==0)ParticleUtil.playerAura(w,player,ParticleUtil.dust(0.2f,0.9f,0.2f,1.5f),3);}
    }
    @Override public void applyPassive(ServerPlayer player,QuirkComponent component){
        var attr=player.getAttribute(Attributes.ARMOR);
        if(attr!=null){attr.removeModifier(PHYS_RESIST);attr.addOrUpdateTransientModifier(new AttributeModifier(PHYS_RESIST,3,AttributeModifier.Operation.ADD_VALUE));}}
    @Override public void removePassive(ServerPlayer player,QuirkComponent component){
        var attr=player.getAttribute(Attributes.ARMOR);if(attr!=null)attr.removeModifier(PHYS_RESIST);}
}