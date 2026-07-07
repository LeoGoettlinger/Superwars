package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.registry.QuirkRegistry;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;
import net.samplecraft.superwars.util.SoundUtil;
/** Quirk: Copy (Neito Monoma) */
public class CopyQuirk extends Quirk {
    public CopyQuirk(){super("copy","Copy",QuirkTier.EMITTER);
    for(int i=1;i<=10;i++){manaCostByLevel[i]=15f-(i*0.5f);cooldownByLevel[i]=200-i*10;}
    addSubAbility(new SubAbility("deep_copy","Deep Copy","Copy at target's current Quirk level.",4,0){
        {manaCost[1]=15;manaCost[2]=12;manaCost[3]=10;cooldown[1]=200;cooldown[2]=170;cooldown[3]=140;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Object stored=c.getActiveData("copied_quirk_id");
            if(stored instanceof String id){var qc2=net.samplecraft.superwars.component.QuirkComponent.get(p);if(qc2!=null){int targetLv=qc2.getQuirkLevel();c.setActiveData("copied_level",targetLv);}}
            SoundUtil.copyActivate(p);setCooldown(c,l);return true;}
    });
    addSubAbility(new SubAbility("extended_hold","Extended Hold","Store & cycle between 2 copied Quirks.",6,1){
        {manaCost[1]=10;cooldown[1]=100;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            Object a=c.getActiveData("copied_quirk_id");Object b=c.getActiveData("copied_quirk_b");
            if(a!=null&&b!=null){c.setActiveData("copied_quirk_id",b);c.setActiveData("copied_quirk_b",a);
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aSwapped to: §e"+b));}
            return true;}
    });
    addSubAbility(new SubAbility("chain_copy","Chain Copy","Copy 3 players in 12s window.",8,2){
        {manaCost[1]=30;cooldown[1]=400;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("chain_copy_ticks",240);
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aChain Copy active — touch up to 3 players!"));
            SoundUtil.copyActivate(p);setCooldown(c,l);return true;}
    });
    addSubAbility(new SubAbility("perfect_imitation","Perfect Imitation","Copied Quirk also includes first 2 sub-abilities.",10,3){
        {manaCost[1]=0;cooldown[1]=20;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            c.setActiveData("perfect_imitation",true);
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aPerfect Imitation: sub-abilities now copied!"));return true;}
    });}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();
        if(!checkAndConsumeMana(player,lv))return false;
        ServerPlayer target=(ServerPlayer)CombatUtil.getLookedAtEntity(player,2);
        if(target!=null){
            var qc=QuirkComponent.get(target);
            if(qc!=null&&qc.getQuirkId()!=null){
                String prev=(String)component.getActiveData("copied_quirk_id");
                if(prev!=null&&component.isSubAbilityUnlocked("extended_hold"))component.setActiveData("copied_quirk_b",prev);
                component.setActiveData("copied_quirk_id",qc.getQuirkId());
                int dur=6000+lv*600;component.setActiveData("copied_quirk_ticks",dur);
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aCopied Quirk: §e"+qc.getQuirk().getDisplayName()+" §a("+dur/20+"s)"));
                ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.4f,0.5f,1f,1.5f),20);
                SoundUtil.copyActivate(player);}}
        else{player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cNo player in range to copy!"));}
        setCooldown(component,lv);return true;
    }
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        Object ct=component.getActiveData("copied_quirk_ticks");
        if(ct instanceof Integer t&&t>0){component.setActiveData("copied_quirk_ticks",t-1);
            if(player.tickCount%15==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.4f,0.5f,1f,0.8f),2);}
        else if(ct instanceof Integer t&&t<=0){component.clearActiveData("copied_quirk_id");component.clearActiveData("copied_quirk_ticks");
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§7Copied Quirk expired."));}
    }
}
