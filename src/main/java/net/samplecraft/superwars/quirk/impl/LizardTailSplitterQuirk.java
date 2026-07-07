package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class LizardTailSplitterQuirk extends Quirk {
    public LizardTailSplitterQuirk(){super("lizard_tail_splitter","Lizard Tail Splitter",QuirkTier.MUTATION);
    for(int i=1;i<=10;i++){damageByLevel[i]=3f+i*0.2f;manaCostByLevel[i]=30f-i*1.5f;cooldownByLevel[i]=400-i*20;}
    addSubAbility(new SubAbility("scatter_bomb","Scatter Bomb","Each segment explodes on contact: 5 hearts.",4,0){
        {damage[1]=5;damage[2]=6;damage[3]=7;manaCost[1]=0;cooldown[1]=20;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            c.setActiveData("scatter_bomb",true);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aScatter Bomb: next split will be explosive!"));return true;}});
    addSubAbility(new SubAbility("tail_whip_reassembly","Tail Whip Reassembly","Reassemble in a spinning whip: 8 hearts in 3-block radius.",6,1){
        {damage[1]=8;damage[2]=10;damage[3]=12;manaCost[1]=20;manaCost[2]=18;manaCost[3]=16;cooldown[1]=200;cooldown[2]=170;cooldown[3]=140;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),3,p).forEach(e->CombatUtil.dealDamage(e,p,getScaledDamage(l)));
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),3,30,ParticleUtil.dust(0.2f,0.8f,0.3f,1.2f));
            SoundUtil.splitBody(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("regenerative_split","Regenerative Split","Segments regen 1 HP/s each while split.",8,2){
        {manaCost[1]=0;cooldown[1]=20;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aRegenerative Split: passive during active split."));return true;}});
    addSubAbility(new SubAbility("infinite_split","Infinite Split","12 micro-segments, 2 hearts each — nearly unavoidable.",10,3){
        {damage[1]=2;damage[2]=2.5f;damage[3]=3;manaCost[1]=50;manaCost[2]=45;manaCost[3]=40;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("split_ticks",300);c.setActiveData("split_segments",12);c.setActiveData("split_dmg",getScaledDamage(l));
            SoundUtil.splitBody(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        int segs=4+lv/2;component.setActiveData("split_ticks",160+lv*10);component.setActiveData("split_segments",segs);component.setActiveData("split_dmg",getScaledDamage(lv));
        ParticleUtil.sphere((ServerLevel)player.level(),player.position().add(0,1,0),2,30,ParticleUtil.dust(0.2f,0.8f,0.3f,1.5f));
        SoundUtil.splitBody(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        Object st=component.getActiveData("split_ticks");
        if(st instanceof Integer t&&t>0){component.setActiveData("split_ticks",t-1);
            if(t%20==0){int segs=(int)component.getActiveData("split_segments");float dmg=(float)(double)component.getActiveData("split_dmg");
                CombatUtil.getEntitiesInRadius((ServerLevel)player.level(),player.position(),6,player).stream().limit(segs).forEach(e->CombatUtil.dealDamage(e,player,dmg));}
            // Regen
            if(component.isSubAbilityUnlocked("regenerative_split")&&t%20==0)player.setHealth(Math.min(player.getMaxHealth(),player.getHealth()+0.5f));
            if(player.tickCount%5==0)ParticleUtil.sphere((ServerLevel)player.level(),player.position().add(0,1,0),2+Math.random(),8,ParticleUtil.dust(0.2f,0.8f,0.3f,0.8f));}
        // Passive regen
        else if(player.tickCount%40==0)player.setHealth(Math.min(player.getMaxHealth(),player.getHealth()+0.5f));
    }
}