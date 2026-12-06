package net.samplecraft.superwars.quirk.impl;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.config.SuperwarsConfig;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class BrainwashingQuirk extends Quirk {
    public static final Set<UUID> BRAINWASHED_PLAYERS=new HashSet<>();
    public BrainwashingQuirk(){super("brainwashing","Brainwashing",QuirkTier.SUPPORT);
    for(int i=1;i<=10;i++){manaCostByLevel[i]=25f-i;cooldownByLevel[i]=400-i*20;}
    addSubAbility(new SubAbility("redirect","Redirect","Commands brainwashed mob to attack specific target.",4,0){
        {manaCost[1]=10;cooldown[1]=100;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            Object t=c.getActiveData("brainwashed_entity");
            if(t instanceof UUID id){var w=(ServerLevel)p.level();var e=w.getEntity(id);
                if(e instanceof LivingEntity le){var target=CombatUtil.getLookedAtEntity(p,20);if(target!=null){if (le instanceof net.minecraft.world.entity.Mob mob) { mob.setTarget(target); }p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aRedirected!"));}}}
            return true;}});
    addSubAbility(new SubAbility("extended_hold_bw","Extended Hold","Current brainwash duration +5s.",6,1){
        {manaCost[1]=15;cooldown[1]=200;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            Object t=c.getActiveData("bw_ticks");if(t instanceof Integer ticks)c.setActiveData("bw_ticks",ticks+100);
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aExtended brainwash!"));return true;}});
    addSubAbility(new SubAbility("deep_brainwash","Deep Brainwash","Brainwashed player also drops held item and cannot sprint.",8,2){
        {manaCost[1]=0;cooldown[1]=20;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){c.setActiveData("deep_bw",true);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aDeep Brainwash: enhanced effect."));return true;}});
    addSubAbility(new SubAbility("puppet_army","Puppet Army","Hold 3 entities brainwashed simultaneously.",10,3){
        {manaCost[1]=0;cooldown[1]=20;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){c.setActiveData("bw_max",3);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aPuppet Army: up to 3 targets!"));return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();
        boolean gaze=SuperwarsConfig.get().useGazeLock;
        if(gaze){
            var t=CombatUtil.getLookedAtEntity(player,10);
            if(t!=null){applyBrainwash(player,component,t,lv);}}
        else{// Mob brainwash in range
            CombatUtil.getEntitiesInRadius(w,player.position(),10,player).stream().filter(e->!(e instanceof ServerPlayer)).limit(1).forEach(e->applyBrainwash(player,component,e,lv));}
        SoundUtil.brainwashActivate(player);setCooldown(component,lv);return true;}
    private void applyBrainwash(ServerPlayer player,QuirkComponent component,LivingEntity target,int lv){
        int dur=100+lv*10;
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,dur,5,false,true));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,dur,2,false,true));
        if(target instanceof ServerPlayer sp){BRAINWASHED_PLAYERS.add(sp.getUUID());sp.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cYou have been brainwashed!"));
            if(component.getActiveData("deep_bw") instanceof Boolean b&&b){sp.drop(sp.getMainHandItem(), true, net.minecraft.util.Prediction.SERVER_ONLY);}}
        component.setActiveData("brainwashed_entity",target.getUUID());component.setActiveData("bw_ticks",dur);
        ParticleUtil.sphere((ServerLevel)player.level(),target.position().add(0,1,0),0.8,15,ParticleUtil.dust(0.4f,0.1f,0.8f,1.5f));
    }
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        Object ticks=component.getActiveData("bw_ticks");
        if(ticks instanceof Integer t&&t>0){component.setActiveData("bw_ticks",t-1);
            Object uid=component.getActiveData("brainwashed_entity");
            if(uid instanceof UUID id){var e=((ServerLevel)player.level()).getEntity(id);
                if(e instanceof ServerPlayer sp&&player.tickCount%5==0)ParticleUtil.playerAura((ServerLevel)player.level(),sp,ParticleUtil.dust(0.4f,0.1f,0.8f,0.8f),2);}
        }else if(ticks instanceof Integer t&&t<=0){
            Object uid=component.getActiveData("brainwashed_entity");
            if(uid instanceof UUID id){BRAINWASHED_PLAYERS.remove(id);component.clearActiveData("brainwashed_entity");component.clearActiveData("bw_ticks");}}}
}