package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;import net.minecraft.world.entity.ai.attributes.*;import net.minecraft.world.effect.*;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;
import net.samplecraft.superwars.component.*;import net.samplecraft.superwars.quirk.base.*;import net.samplecraft.superwars.util.*;import java.util.*;
public class BeastQuirk extends Quirk {
    private static final UUID SPEED_MOD=UUID.fromString("e1f2a3b4-c5d6-7890-4567-89abcdef0123");
    private static final UUID MELEE_MOD=UUID.fromString("f2a3b4c5-d6e7-8901-5678-9abcdef01234");
    public BeastQuirk(){super("beast","Beast",QuirkTier.TRANSFORMATION);
    float[]d={0,8f,8.8f,9.6f,10.4f,12f,12.9f,13.9f,15f,16.2f,18f};float[]m={0,35f,33f,31f,29f,27f,25f,23f,21f,19f,16f};int[]c={0,500,475,450,425,400,375,350,325,300,275};
    for(int i=1;i<=10;i++){damageByLevel[i]=d[i];manaCostByLevel[i]=m[i];cooldownByLevel[i]=c[i];}
    addSubAbility(new SubAbility("primal_roar","Primal Roar","Roar: mobs flee 5s, players get Weakness + Slowness 3s.",4,0){
        {manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),8,p).forEach(e->{CombatUtil.weaken(e,3,0);CombatUtil.applyEffect(e, MobEffects.SLOWNESS,3,1);});
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),8,40,ParticleTypes.CLOUD);
            SoundUtil.beastRoar(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("feral_frenzy","Feral Frenzy","During Beast mode: attack speed doubles for 4s.",6,1){
        {manaCost[1]=20;manaCost[2]=18;manaCost[3]=15;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(!c.isToggleActive("beast_active")){p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§cActivate Beast form first!"));return false;}
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            p.addEffect(new MobEffectInstance(MobEffects.HASTE,80+(l-1)*10,2,false,true));
            ParticleUtil.playerAura((ServerLevel)p.level(),p,ParticleUtil.dust(0.5f,0.3f,0.1f,1.5f),15);
            SoundUtil.beastRoar(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("pack_howl","Pack Howl","Summons 3 wolf companions for 20s.",8,2){
        {manaCost[1]=30;manaCost[2]=27;manaCost[3]=24;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            // Use wolf animal as pack companion (simplified: 3 wolves spawned with strength)
            ServerLevel w=(ServerLevel)p.level();
            for(int i=0;i<3;i++){double a=Math.PI/1.5*i;
                net.minecraft.world.entity.EntityType<?> wolfType = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(Identifier.fromNamespaceAndPath("minecraft", "wolf")).orElseThrow().value();
                net.minecraft.world.entity.Entity wolfEnt = wolfType.create(w, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
                if (wolfEnt == null) continue;
                wolfEnt.setPos(p.getX() + Math.cos(a)*2, p.getY(), p.getZ() + Math.sin(a)*2);
                if (wolfEnt instanceof net.minecraft.world.entity.animal.wolf.Wolf w2) w2.tame(p);
                if (wolfEnt instanceof net.minecraft.world.entity.LivingEntity wle) wle.addEffect(new MobEffectInstance(MobEffects.STRENGTH,400+(l-1)*20,1,false,false));
                w.addFreshEntity(wolfEnt);}
            SoundUtil.beastRoar(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("apex_predator","Apex Predator","Passive: 1 HP per kill + 1 Strength stack per kill (max 5) in beast mode.",10,3){
        {manaCost[1]=0;cooldown[1]=20;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§aApex Predator: passive during Beast mode."));return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        boolean active=component.isToggleActive("beast_active");int lv=component.getQuirkLevel();
        if(active){component.setToggle("beast_active",false);removeBeastEffects(player);
            component.setCooldown("primary",(int)(cooldownByLevel[lv]*net.samplecraft.superwars.config.SuperwarsConfig.get().cooldownMultiplier));return true;}
        if(!checkCooldown(player,component))return false;if(!checkAndConsumeMana(player,lv))return false;
        component.setToggle("beast_active",true);applyBeastEffects(player,lv);
        ParticleUtil.sphere((ServerLevel)player.level(),player.position().add(0,1,0),3,40,ParticleUtil.dust(0.5f,0.3f,0.1f,1.5f));
        SoundUtil.beastTransform(player);setCooldown(component,lv);return true;}
    private void applyBeastEffects(ServerPlayer p,int lv){
        float spd=0.3f+(lv-1)*0.022f,atk=0.6f+(lv-1)*0.044f;
        var sa=p.getAttribute(Attributes.MOVEMENT_SPEED);var ma=p.getAttribute(Attributes.ATTACK_DAMAGE);
        if(sa!=null){sa.removeModifier(Identifier.fromNamespaceAndPath("superwars", "beast_speed"));sa.addOrUpdateTransientModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("superwars", "beast_speed"), spd, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));}
        if(ma!=null){ma.removeModifier(Identifier.fromNamespaceAndPath("superwars", "beast_melee"));ma.addOrUpdateTransientModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("superwars", "beast_melee"), atk, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));}
        p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,Integer.MAX_VALUE,0,false,false));}
    private void removeBeastEffects(ServerPlayer p){
        var sa=p.getAttribute(Attributes.MOVEMENT_SPEED);var ma=p.getAttribute(Attributes.ATTACK_DAMAGE);
        if(sa!=null)sa.removeModifier(Identifier.fromNamespaceAndPath("superwars", "beast_speed"));if(ma!=null)ma.removeModifier(Identifier.fromNamespaceAndPath("superwars", "beast_melee"));
        p.removeEffect(MobEffects.RESISTANCE);}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        if(!component.isToggleActive("beast_active"))return;
        ManaComponent mana=ManaComponent.get(player);
        if(mana==null||!mana.consumeRaw(35f/20f/4f)){component.setToggle("beast_active",false);removeBeastEffects(player);return;}
        if(player.tickCount%6==0)ParticleUtil.playerAura((ServerLevel)player.level(),player,ParticleUtil.dust(0.5f,0.3f,0.1f,1f),3);}
    @Override public void applyPassive(ServerPlayer player,QuirkComponent component){
        var sa=player.getAttribute(Attributes.MOVEMENT_SPEED);var ma=player.getAttribute(Attributes.ATTACK_DAMAGE);
        if(sa!=null){sa.removeModifier(Identifier.fromNamespaceAndPath("superwars", "beast_speed"));sa.addOrUpdateTransientModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("superwars", "beast_speed"), 0.1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));}
        if(ma!=null){ma.removeModifier(Identifier.fromNamespaceAndPath("superwars", "beast_melee"));ma.addOrUpdateTransientModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("superwars", "beast_melee"), 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));}}
    @Override public void removePassive(ServerPlayer player,QuirkComponent component){
        component.setToggle("beast_active",false);removeBeastEffects(player);}
}