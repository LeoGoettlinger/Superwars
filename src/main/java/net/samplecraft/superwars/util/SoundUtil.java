package net.samplecraft.superwars.util;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Central sound-playing utility for all Superwars abilities.
 *
 * ALL sounds used here are vanilla Minecraft SoundEvents — zero copyright risk.
 * Sounds are played server-side via ServerLevel.playSound(), which broadcasts
 * to all nearby clients automatically.
 *
 * Quick reference of sounds used per ability:
 *
 * ONE FOR ALL  — lightning_thunder, generic_explode
 * EXPLOSION    — entity.creeper.primed + generic.explode
 * ICE          — block.glass.break, block.powder_snow.step
 * FIRE         — entity.blaze.shoot, block.fire.ambient
 * ZERO GRAVITY — entity.enderman.teleport (soft)
 * ENGINE       — entity.minecart.riding (fast)
 * FROG         — entity.frog.tongue (vanilla 1.19+)
 * DARK SHADOW  — entity.warden.sonic_boom
 * HARDENING    — block.stone.break
 * ACID         — entity.generic.splash + entity.slime.attack
 * EARPHONE     — block.note_block.basedrum (bass pulse)
 * ELECTRIFY    — entity.lightning_bolt.thunder
 * NAVAL LASER  — entity.blaze.shoot (high pitch)
 * INVISIBILITY — entity.enderman.teleport
 * TAPE         — entity.fishing_bobber.splash
 * RASENGAN     — entity.firework_rocket.blast + entity.wind_charge.burst
 * CHIDORI      — entity.lightning_bolt.impact + entity.creeper.death
 * SHADOW CLONE — entity.witch.ambient (poof)
 * DOMAIN       — entity.warden.roar + entity.ender_dragon.ambient
 * MALEVOLENT   — entity.warden.sonic_boom + entity.creeper.death
 * QUEST DONE   — entity.experience_orb.pickup + block.note_block.pling
 * MANA EMPTY   — entity.bat.hurt
 * BRAINWASH    — entity.enderman.stare
 * BONE CANNON  — entity.arrow.shoot + entity.firework_rocket.launch
 * ACID SPRAY   — entity.generic.splash
 * BLOOD CTRL   — entity.creeper.primed
 * CEMENT       — block.gravel.fall
 * CLONES       — entity.slime.squish
 * HOMING       — entity.arrow.shoot
 * HOUND DOG    — entity.wolf.growl + entity.wolf.howl
 * SLEEP GAS    — entity.witch.drink
 * EXCAVATION   — block.gravel.break + entity.tnt.primed
 * VOICE        — entity.warden.sonic_boom (loud)
 * MUSHROOM     — block.grass.break (puff)
 * COMIC        — block.note_block.pling + entity.tnt.primed
 */
public class SoundUtil {

    // ──────────────────────────────────────────────────────────
    //  GENERIC HELPERS
    // ──────────────────────────────────────────────────────────

    /** Play a vanilla sound at a world position (heard by all nearby players). */
    public static void play(ServerLevel world, Vec3 pos, SoundEvent sound, float volume, float pitch) {
        world.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Play a sound centered on a specific player. */
    public static void playAt(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        play((net.minecraft.server.level.ServerLevel) player.level(), player.position(), sound, volume, pitch);
    }

    // ──────────────────────────────────────────────────────────
    //  QUIRK-SPECIFIC SOUNDS  (all vanilla)
    // ──────────────────────────────────────────────────────────

    // One For All
    public static void oneForAllSmash(ServerPlayer p) {
        playAt(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.0f, 0.5f);
        playAt(p, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.4f);
    }
    public static void oneForAllCharge(ServerPlayer p) {
        playAt(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6f, 1.8f);
    }

    // Explosion (Bakugo)
    public static void explosionBlast(ServerPlayer p) {
        playAt(p, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 1.0f);
        playAt(p, SoundEvents.CREEPER_PRIMED, 0.5f, 2.0f);
    }

    // Half-Cold Half-Hot (Todoroki)
    public static void iceAttack(ServerPlayer p) {
        playAt(p, SoundEvents.GLASS_BREAK, 0.7f, 0.6f);
        playAt(p, SoundEvents.POWDER_SNOW_STEP, 0.8f, 0.8f);
    }
    public static void fireAttack(ServerPlayer p) {
        playAt(p, SoundEvents.BLAZE_SHOOT, 0.9f, 0.8f);
        playAt(p, SoundEvents.FIRE_AMBIENT, 0.6f, 1.2f);
    }

    // Zero Gravity
    public static void zeroGravityActivate(ServerPlayer p) {
        playAt(p, SoundEvents.ENDERMAN_TELEPORT, 0.5f, 1.6f);
    }
    public static void meteoImpact(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.9f);
    }

    // Engine (Iida)
    public static void engineBurst(ServerPlayer p) {
        playAt(p, SoundEvents.MINECART_RIDING, 0.9f, 2.0f);
        playAt(p, SoundEvents.GENERIC_EXPLODE.value(), 0.3f, 2.0f);
    }

    // Frog (Asui)
    public static void tongueSnap(ServerPlayer p) {
        playAt(p, SoundEvents.FROG_TONGUE, 0.9f, 1.0f);
    }

    // Dark Shadow (Tokoyami)
    public static void darkShadowAttack(ServerPlayer p) {
        playAt(p, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 0.7f);
    }
    public static void ragnarokActivate(ServerPlayer p) {
        playAt(p, SoundEvents.WARDEN_ROAR, 1.0f, 0.5f);
    }

    // Hardening / Steel
    public static void hardenActivate(ServerPlayer p) {
        playAt(p, SoundEvents.STONE_BREAK, 0.9f, 0.8f);
        playAt(p, SoundEvents.ANVIL_LAND, 0.5f, 1.5f);
    }
    public static void hardenDeactivate(ServerPlayer p) {
        playAt(p, SoundEvents.STONE_BREAK, 0.6f, 1.2f);
    }

    // Acid (Ashido)
    public static void acidSpray(ServerPlayer p) {
        playAt(p, SoundEvents.GENERIC_SPLASH, 0.8f, 0.8f);
        playAt(p, SoundEvents.SLIME_ATTACK, 0.6f, 0.7f);
    }

    // Earphone Jack (Jiro)
    public static void heartbeatPulse(ServerPlayer p) {
        playAt(p, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1.0f, 0.5f);
    }
    public static void sonicBoom(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.WARDEN_SONIC_BOOM, 1.0f, 1.0f);
    }

    // Electrification (Kaminari)
    public static void electricDischarge(ServerPlayer p) {
        playAt(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.9f, 1.3f);
    }
    public static void lightningBolt(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0f, 1.0f);
    }

    // Naval Laser (Aoyama)
    public static void navalLaserFire(ServerPlayer p) {
        playAt(p, SoundEvents.BLAZE_SHOOT, 0.8f, 1.6f);
        playAt(p, SoundEvents.FIREWORK_ROCKET_BLAST, 0.4f, 2.0f);
    }

    // Invisibility (Hagakure)
    public static void invisActivate(ServerPlayer p) {
        playAt(p, SoundEvents.ENDERMAN_TELEPORT, 0.5f, 1.2f);
    }
    public static void lightRefraction(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.FIREWORK_ROCKET_BLAST, 0.7f, 2.0f);
    }

    // Dupli-Arms (Shoji)
    public static void tentacleStrike(ServerPlayer p) {
        playAt(p, SoundEvents.SQUID_SQUIRT, 0.8f, 0.9f);
    }

    // Tail (Ojiro)
    public static void tailSpin(ServerPlayer p) {
        playAt(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.8f);
    }

    // Anivoice (Koda)
    public static void anivoiceCommand(ServerPlayer p) {
        playAt(p, SoundEvents.ENTITY_WOLF_HOWL.value(), 0.7f, 0.7f);
    }

    // Sugar Rush (Sato)
    public static void sugarRushActivate(ServerPlayer p) {
        playAt(p, SoundEvents.PLAYER_LEVELUP, 0.6f, 1.4f);
        playAt(p, SoundEvents.GENERIC_EAT.value(), 0.8f, 1.0f);
    }

    // Tape (Sero)
    public static void tapeShoot(ServerPlayer p) {
        playAt(p, SoundEvents.FISHING_BOBBER_SPLASH, 0.6f, 1.4f);
    }
    public static void tapeHit(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.SLIME_SQUISH, 0.7f, 1.2f);
    }

    // Pop Off (Mineta)
    public static void popOffThrow(ServerPlayer p) {
        playAt(p, SoundEvents.SLIME_SQUISH_SMALL, 0.8f, 1.6f);
    }
    public static void popOffStick(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.SLIME_ATTACK, 0.6f, 0.9f);
    }

    // Rasengan
    public static void rasenganCharge(ServerPlayer p) {
        playAt(p, SoundEvents.FIREWORK_ROCKET_BLAST, 0.8f, 1.8f);
    }
    public static void rasenganImpact(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f, 0.8f);
        play(w, pos, SoundEvents.FIREWORK_ROCKET_BLAST, 0.7f, 0.6f);
    }

    // Chidori
    public static void chidoriCharge(ServerPlayer p) {
        playAt(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.7f, 1.4f);
        playAt(p, SoundEvents.CREEPER_DEATH, 0.3f, 2.0f);
    }
    public static void chidoriImpact(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.0f, 1.0f);
    }

    // Shadow Clone
    public static void shadowCloneSpawn(ServerPlayer p) {
        playAt(p, SoundEvents.WITCH_AMBIENT, 0.7f, 0.6f);
    }
    public static void shadowClonePop(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.WITCH_DEATH, 0.5f, 1.2f);
    }

    // Domain Expansion: Infinite Void
    public static void infiniteVoidOpen(ServerPlayer p) {
        playAt(p, SoundEvents.ENDER_DRAGON_AMBIENT, 0.6f, 0.4f);
        playAt(p, SoundEvents.WARDEN_ROAR, 0.8f, 0.3f);
    }

    // Domain Expansion: Malevolent Shrine
    public static void malevolentShrineOpen(ServerPlayer p) {
        playAt(p, SoundEvents.WARDEN_ROAR, 1.0f, 0.5f);
        playAt(p, SoundEvents.WARDEN_SONIC_BOOM, 0.7f, 0.4f);
    }
    public static void malevolentSlash(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 0.6f);
    }

    // Steel / Big Fist
    public static void steelHarden(ServerPlayer p) {
        playAt(p, SoundEvents.ANVIL_LAND, 0.5f, 1.2f);
    }
    public static void bigFistSmash(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 0.7f);
        play(w, pos, SoundEvents.STONE_BREAK, 0.8f, 0.5f);
    }

    // Vines (Shiozaki)
    public static void vinesGrow(ServerPlayer p) {
        playAt(p, SoundEvents.GRASS_BREAK, 0.8f, 0.7f);
        playAt(p, SoundEvents.BAMBOO_WOOD_STEP, 0.6f, 0.5f);
    }

    // Softening (Honenuki)
    public static void softenGround(ServerPlayer p) {
        playAt(p, SoundEvents.GRAVEL_FALL, 0.9f, 0.6f);
    }

    // Black (Kuroiro)
    public static void blackMerge(ServerPlayer p) {
        playAt(p, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 0.5f);
    }
    public static void shadowStep(ServerPlayer p) {
        playAt(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.2f);
    }

    // Poltergeist (Yanagi)
    public static void telekinesisSweep(ServerPlayer p) {
        playAt(p, SoundEvents.WITCH_THROW, 0.7f, 0.8f);
    }

    // Lizard Tail Splitter
    public static void splitBody(ServerPlayer p) {
        playAt(p, SoundEvents.SLIME_SQUISH, 0.8f, 0.6f);
    }

    // Horn Cannon (Tsunotori)
    public static void hornFire(ServerPlayer p) {
        playAt(p, SoundEvents.ARROW_SHOOT, 0.9f, 0.7f);
        playAt(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.5f, 0.8f);
    }
    public static void hornImpact(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.ARROW_HIT_PLAYER, 0.9f, 0.9f);
    }

    // Cemedine (Bondo)
    public static void glueSpray(ServerPlayer p) {
        playAt(p, SoundEvents.FISHING_BOBBER_SPLASH, 0.7f, 0.5f);
    }

    // Gyrate (Kaibara)
    public static void gyrate(ServerPlayer p) {
        playAt(p, SoundEvents.GRINDSTONE_USE, 0.9f, 1.8f);
    }

    // Razor Sharp (Kamakiri)
    public static void bladeExtend(ServerPlayer p) {
        playAt(p, SoundEvents.AXE_STRIP.value(), 0.8f, 1.5f);
    }
    public static void bladeSlash(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 1.2f);
    }

    // Weld (Awase)
    public static void weldActivate(ServerPlayer p) {
        playAt(p, SoundEvents.LAVA_POP, 0.8f, 2.0f);
        playAt(p, SoundEvents.FIRE_AMBIENT, 0.5f, 2.0f);
    }

    // Mushroom (Komori)
    public static void sporeRelease(ServerPlayer p) {
        playAt(p, SoundEvents.GRASS_BREAK, 0.6f, 1.6f);
    }

    // Comic (Fukidashi)
    public static void comicEffect(ServerPlayer p, String type) {
        switch (type) {
            case "BOOM" -> playAt(p, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 1.0f);
            case "ZAP"  -> playAt(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.8f, 1.5f);
            case "WHAM" -> playAt(p, SoundEvents.PLAYER_ATTACK_STRONG, 1.0f, 0.8f);
            case "SPLASH" -> playAt(p, SoundEvents.GENERIC_SPLASH, 0.9f, 0.8f);
            case "FWOOSH" -> playAt(p, SoundEvents.BLAZE_SHOOT, 0.8f, 0.9f);
            case "CRUNCH" -> playAt(p, SoundEvents.WARDEN_SONIC_BOOM, 0.6f, 1.2f);
        }
    }

    // Scales (Rin)
    public static void scalesHarden(ServerPlayer p) {
        playAt(p, SoundEvents.TURTLE_AMBIENT_LAND, 0.7f, 0.8f);
    }

    // Twin Impact (Shoda)
    public static void twinImpactFirst(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.PLAYER_ATTACK_STRONG, 1.0f, 1.0f);
    }
    public static void twinImpactSecond(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 1.2f);
    }

    // Beast (Shishida)
    public static void beastTransform(ServerPlayer p) {
        playAt(p, SoundEvents.POLAR_BEAR_WARNING, 1.0f, 0.6f);
    }
    public static void beastRoar(ServerPlayer p) {
        playAt(p, SoundEvents.ENDER_DRAGON_GROWL, 0.8f, 0.8f);
    }

    // Brainwashing (Shinsou)
    public static void brainwashActivate(ServerPlayer p) {
        playAt(p, SoundEvents.ENDERMAN_STARE, 0.8f, 0.5f);
    }

    // Erasure (Aizawa)
    public static void erasureActivate(ServerPlayer p) {
        playAt(p, SoundEvents.ENDERMAN_STARE, 0.5f, 1.2f);
    }

    // All Might
    public static void allMightSmash(ServerPlayer p) {
        playAt(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.0f, 0.4f);
        playAt(p, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.7f);
    }

    // Black Hole (Thirteen)
    public static void blackHoleOpen(ServerPlayer p) {
        playAt(p, SoundEvents.ENDER_DRAGON_AMBIENT, 0.7f, 0.3f);
    }

    // Blood Control (Kan)
    public static void bloodControl(ServerPlayer p) {
        playAt(p, SoundEvents.CREEPER_PRIMED, 0.6f, 0.7f);
    }

    // Cement (Cementoss)
    public static void cementMove(ServerPlayer p) {
        playAt(p, SoundEvents.GRAVEL_FALL, 0.8f, 0.8f);
        playAt(p, SoundEvents.STONE_STEP, 0.7f, 0.5f);
    }

    // Clones (Ectoplasm)
    public static void cloneSpawn(ServerPlayer p) {
        playAt(p, SoundEvents.SLIME_SQUISH, 0.8f, 0.5f);
        playAt(p, SoundEvents.WITCH_AMBIENT, 0.5f, 0.7f);
    }

    // Homing (Snipe)
    public static void homingShot(ServerPlayer p) {
        playAt(p, SoundEvents.ARROW_SHOOT, 1.0f, 1.0f);
    }
    public static void homingHit(ServerLevel w, Vec3 pos) {
        play(w, pos, SoundEvents.ARROW_HIT_PLAYER, 1.0f, 0.9f);
    }

    // Hound Dog (Inui)
    public static void houndHowl(ServerPlayer p) {
        playAt(p, SoundEvents.ENTITY_WOLF_HOWL.value(), 1.0f, 0.7f);
        playAt(p, SoundEvents.ENTITY_WOLF_GROWL.value(), 0.8f, 0.5f);
    }

    // Somnambulist (Midnight)
    public static void sleepGas(ServerPlayer p) {
        playAt(p, SoundEvents.WITCH_DRINK, 0.7f, 0.6f);
    }

    // Excavation (Power Loader)
    public static void excavate(ServerPlayer p) {
        playAt(p, SoundEvents.GRAVEL_BREAK, 1.0f, 0.5f);
        playAt(p, SoundEvents.TNT_PRIMED, 0.6f, 0.8f);
    }

    // Voice (Present Mic)
    public static void voiceBlast(ServerPlayer p) {
        playAt(p, SoundEvents.WARDEN_SONIC_BOOM, 1.0f, 1.0f);
        playAt(p, SoundEvents.ENDER_DRAGON_GROWL, 0.6f, 1.4f);
    }

    // High Intelligence (Nezu)
    public static void tacticalScan(ServerPlayer p) {
        playAt(p, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 1.5f);
    }

    // Copy (Monoma)
    public static void copyActivate(ServerPlayer p) {
        playAt(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.4f);
        playAt(p, SoundEvents.WITCH_AMBIENT, 0.5f, 1.2f);
    }

    // Size (Kodai)
    public static void sizeShift(ServerPlayer p) {
        playAt(p, SoundEvents.ENDERMAN_TELEPORT, 0.4f, 1.8f);
    }

    // Universal: Quest complete / mana empty
    public static void questComplete(ServerPlayer p) {
        playAt(p, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 0.8f);
        playAt(p, SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 1.5f);
    }
    public static void manaEmpty(ServerPlayer p) {
        playAt(p, SoundEvents.BAT_HURT, 0.5f, 0.6f);
    }
}
