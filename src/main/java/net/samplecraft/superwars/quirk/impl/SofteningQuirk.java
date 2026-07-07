package net.samplecraft.superwars.quirk.impl;
import net.minecraft.world.effect.MobEffects;import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.component.QuirkComponent;import net.samplecraft.superwars.quirk.base.Quirk;import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.util.CombatUtil;import net.samplecraft.superwars.util.ParticleUtil;import net.samplecraft.superwars.util.SoundUtil;
public class SofteningQuirk extends Quirk {
    public SofteningQuirk(){super("softening","Softening",QuirkTier.EMITTER);
    for(int i=1;i<=10;i++){manaCostByLevel[i]=20f-i;cooldownByLevel[i]=240-i*10;}
    addSubAbility(new SubAbility("sinkhole","Sinkhole","Deep soft pit (3 blocks) trapping one entity.",4,0){
        {manaCost[1]=20;manaCost[2]=18;manaCost[3]=15;cooldown[1]=300;cooldown[2]=260;cooldown[3]=220;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,8);
            if(t!=null){CombatUtil.root(t,CombatUtil.scaleCC(6,t instanceof ServerPlayer));CombatUtil.applyEffect(t, MobEffects.LEVITATION,2,0);t.setDeltaMovement(t.getDeltaMovement().x,-0.3,t.getDeltaMovement().z);}
            ParticleUtil.sphere((ServerLevel)p.level(),t!=null?t.position():p.position(),1,15,ParticleUtil.dust(0.5f,0.3f,0.1f,1.2f));
            SoundUtil.softenGround(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("soft_fist","Soft Fist","Softens target on melee: armour reduced 30% for 5s.",6,1){
        {manaCost[1]=18;manaCost[2]=16;manaCost[3]=14;cooldown[1]=200;cooldown[2]=170;cooldown[3]=140;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            var t=CombatUtil.getLookedAtEntity(p,3);
            if(t!=null){CombatUtil.applyEffect(t, MobEffects.WEAKNESS,5,1);ParticleUtil.sphere((ServerLevel)p.level(),t.position().add(0,1,0),0.8,10,ParticleUtil.dust(0.5f,0.3f,0.1f,1.2f));}
            SoundUtil.softenGround(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("quicksand_trap","Quicksand Trap","Invisible ground trap: first entity rooted 8s.",8,2){
        {manaCost[1]=22;manaCost[2]=20;manaCost[3]=18;cooldown[1]=400;cooldown[2]=360;cooldown[3]=320;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            Vec3 pos=p.getEyePosition().add(p.getLookAngle().scale(6));
            c.setActiveData("trap_pos",pos);c.setActiveData("trap_ticks",200);c.setActiveData("trap_dur",8+l);
            SoundUtil.softenGround(p);setCooldown(c,l);return true;}});
    addSubAbility(new SubAbility("terrain_warp","Terrain Warp","Softens ALL blocks in 6-block radius for 8s.",10,3){
        {manaCost[1]=45;manaCost[2]=40;manaCost[3]=35;cooldown[1]=600;cooldown[2]=540;cooldown[3]=480;}
        @Override public boolean activate(ServerPlayer p,QuirkComponent c,int l){
            if(isOnCooldown(c)||!consumeMana(p,l))return false;
            c.setActiveData("terrain_warp_ticks",160);
            CombatUtil.getEntitiesInRadius((ServerLevel)p.level(),p.position(),6,p).forEach(e->{CombatUtil.root(e,8);CombatUtil.applyEffect(e, MobEffects.SLOWNESS,8,4);});
            ParticleUtil.sphere((ServerLevel)p.level(),p.position(),6,60,ParticleUtil.dust(0.5f,0.3f,0.1f,1.5f));
            SoundUtil.softenGround(p);setCooldown(c,l);return true;}});}
    @Override public boolean activate(ServerPlayer player,QuirkComponent component,int held){
        if(!checkCooldown(player,component))return false;int lv=component.getQuirkLevel();if(!checkAndConsumeMana(player,lv))return false;
        ServerLevel w=(ServerLevel)player.level();double area=4+lv*0.4;
        CombatUtil.getEntitiesInRadius(w,player.position(),area,player).forEach(e->{CombatUtil.root(e,CombatUtil.scaleCC(10,e instanceof ServerPlayer));CombatUtil.applyEffect(e, MobEffects.SLOWNESS,10,3);});
        ParticleUtil.sphere(w,player.position(),area,30,ParticleUtil.dust(0.5f,0.3f,0.1f,1.2f));
        SoundUtil.softenGround(player);setCooldown(component,lv);return true;}
    @Override public void tickActive(ServerPlayer player,QuirkComponent component){
        ServerLevel w=(ServerLevel)player.level();
        Object trap=component.getActiveData("trap_ticks");
        if(trap instanceof Integer t&&t>0){component.setActiveData("trap_ticks",t-1);
            Object pos=component.getActiveData("trap_pos");
            if(pos instanceof Vec3 tp){
                if(!CombatUtil.getEntitiesInRadius(w,tp,2,player).isEmpty()){
                    int dur=(int)(double)component.getActiveData("trap_dur");
                    CombatUtil.getEntitiesInRadius(w,tp,2,player).forEach(e->{CombatUtil.root(e,dur);CombatUtil.applyEffect(e, MobEffects.SLOWNESS,dur,4);});
                    ParticleUtil.burst(w,tp.add(0, 1, 0),20,ParticleUtil.dust(0.5f,0.3f,0.1f,1.5f),0.3);
                    component.clearActiveData("trap_ticks");component.clearActiveData("trap_pos");}
                else if(player.tickCount%8==0)ParticleUtil.burst(w,tp.add(0,0.1,0),3,ParticleUtil.dust(0.5f,0.3f,0.1f,0.5f),0.1);}}
    }
}