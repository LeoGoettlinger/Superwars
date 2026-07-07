package net.samplecraft.superwars.quirk.impl;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;
import net.samplecraft.superwars.util.ParticleUtil;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Quirk: Erasure (Shota Aizawa)
 * Maintains LOS with a target to suppress their Quirk.
 * Eyes glow red; hair/scarf floats.
 */
public class ErasureQuirk extends Quirk {

    private static final float[] MANA_PER_S = {0,10,10,9,9,8,8,7,7,6,5};

    // Globally track whose Quirks are currently erased (by player UUID)
    public static final Set<UUID> ERASED_PLAYERS = new HashSet<>();

    public ErasureQuirk() {
        super("erasure", "Erasure", QuirkTier.SUPPORT);
        for (int i = 1; i <= 10; i++) {
            manaCostByLevel[i] = MANA_PER_S[i]; cooldownByLevel[i] = 100;
        }

        addSubAbility(new SubAbility("binding_cloth","Binding Cloth","Throw capture scarf: wraps target 5s, 3 hearts.",4,0){
            {damage[1]=3;damage[2]=4;damage[3]=5;manaCost[1]=18;manaCost[2]=16;manaCost[3]=14;cooldown[1]=200;cooldown[2]=170;cooldown[3]=140;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                LivingEntity t=CombatUtil.getLookedAtEntity(p,12);
                if(t!=null){
                    CombatUtil.dealDamage(t,p,getScaledDamage(l));
                    CombatUtil.root(t,CombatUtil.scaleCC(5,t instanceof ServerPlayer));
                    ParticleUtil.sphere((ServerLevel)p.level(),t.position().add(0,1,0),1,20,ParticleUtil.dust(0.2f,0.2f,0.2f,1.2f));
                }
                setCooldown(c,l);return true;}
        });

        addSubAbility(new SubAbility("multi_erasure","Multi-Erasure","Erase Quirks of 2 targets simultaneously.",6,1){
            {manaCost[1]=15;manaCost[2]=12;manaCost[3]=10;cooldown[1]=100;cooldown[2]=80;cooldown[3]=60;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                c.setActiveData("multi_erasure_mode",true);
                p.sendSystemMessage(Component.literal("§cMulti-Erasure active — look at targets to erase 2."),true);
                setCooldown(c,l);return true;}
        });

        addSubAbility(new SubAbility("capture_expert","Capture Expert","Binding scarf wraps 3 targets in fan throw.",8,2){
            {damage[1]=3;damage[2]=4;damage[3]=5;manaCost[1]=28;manaCost[2]=25;manaCost[3]=22;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                ServerLevel w=(ServerLevel)p.level();Vec3 look=p.getLookAngle();
                CombatUtil.getEntitiesInCone(w,p.getEyePosition(),look,10,30,p).stream().limit(3).forEach(e->{
                    CombatUtil.dealDamage(e,p,getScaledDamage(l)); CombatUtil.root(e,CombatUtil.scaleCC(5,e instanceof ServerPlayer));
                    ParticleUtil.sphere(w,e.position().add(0,1,0),1,15,ParticleUtil.dust(0.2f,0.2f,0.2f,1.2f));
                });
                setCooldown(c,l);return true;}
        });

        addSubAbility(new SubAbility("permanent_seal","Permanent Seal","Seal one target's Quirk for 30s.",10,3){
            {manaCost[1]=40;manaCost[2]=36;manaCost[3]=32;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
            @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
                if(isOnCooldown(c)||!consumeMana(p,l))return false;
                LivingEntity t=CombatUtil.getLookedAtEntity(p,10);
                if(t instanceof ServerPlayer sp){
                    ERASED_PLAYERS.add(sp.getUUID());
                    sp.sendSystemMessage(Component.literal("§cYour Quirk has been sealed!"),true);
                    // Schedule removal after 600 ticks
                    net.samplecraft.superwars.world.ScheduledErasureRemover.schedule(sp.getUUID(),600+(l-1)*100);
                }
                setCooldown(c,l);return true;}
        });
    }

    @Override
    public boolean activate(ServerPlayer player, QuirkComponent component, int held) {
        // Toggle: hold to erase (costs Mana per tick)
        boolean erasing = component.isToggleActive("erasing");
        if (erasing) {
            component.setToggle("erasing", false);
            clearErasureTargets(component);
        } else {
            component.setToggle("erasing", true);
            // Eyes glow red
            ParticleUtil.playerAura((ServerLevel)player.level(), player, ParticleUtil.dust(1f,0.1f,0.1f,1.2f), 10);
        }
        return true;
    }

    @Override
    public void tickActive(ServerPlayer player, QuirkComponent component) {
        ServerLevel w = (ServerLevel)player.level();

        if (!component.isToggleActive("erasing")) return;

        ManaComponent mana = ManaComponent.get(player);
        int lv = component.getQuirkLevel();
        if (mana == null || !mana.consumeRaw(MANA_PER_S[lv] / 20f)) {
            component.setToggle("erasing", false);
            clearErasureTargets(component);
            return;
        }

        // Red eyes: particles
        if (player.tickCount % 5 == 0) {
            Vec3 eyePos = player.getEyePosition();
            w.sendParticles(ParticleUtil.dust(1f,0.1f,0.1f,1f), eyePos.x, eyePos.y, eyePos.z, 3, 0.05, 0.05, 0.05, 0);
            // Hair/scarf floating up
            w.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY()+2, player.getZ(), 2, 0.2, 0.1, 0.2, 0.02);
        }

        // Erase LOS target
        LivingEntity target = CombatUtil.getLookedAtEntity(player, 10);
        if (target instanceof ServerPlayer sp) {
            ERASED_PLAYERS.add(sp.getUUID());
            component.setActiveData("erased_target", sp.getUUID());
            // Notify
            if (player.tickCount % 20 == 0)
                sp.sendSystemMessage(Component.literal("§cYour Quirk is being erased by Aizawa!"));
        } else {
            // Clear if not looking at a player
            clearErasureTargets(component);
        }
    }

    private void clearErasureTargets(QuirkComponent component) {
        Object target = component.getActiveData("erased_target");
        if (target instanceof UUID id) ERASED_PLAYERS.remove(id);
        component.clearActiveData("erased_target");
    }

    @Override
    public void applyPassive(ServerPlayer player, QuirkComponent component) {
        // Silent movement — handled in mixin (no footstep sounds)
    }

    /** Check if a player's Quirk is currently erased. */
    public static boolean isErased(UUID playerUuid) {
        return ERASED_PLAYERS.contains(playerUuid);
    }
}
