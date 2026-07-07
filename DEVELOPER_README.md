# Superwars v3 — Developer README
## ✅ COMPLETE — All 52 Quirks Implemented, All Systems Wired

---

## Build & Setup

### Requirements
- Java 21+
- Gradle 8+ (wrapper included)
- Minecraft **1.21.4** (Yarn mappings 1.21.4+build.8)
- Fabric Loader **0.16.9+**
- Fabric API **0.110.0+1.21.4**

### Required Third-Party Library
This mod uses **Cardinal Components API** for persistent player data (Mana, Quirk components).

Add to `build.gradle` dependencies block:
```groovy
modImplementation "dev.onyxstudios.cardinal-components-api:cardinal-components-api:6.1.1"
```

Add to `fabric.mod.json` entrypoints:
```json
"cardinal-components": ["net.samplecraft.superwars.registry.SuperwarsComponents"]
```

### Build
```bash
./gradlew build
```
Output: `build/libs/superwars-3.0.0.jar`

---

## Sound System

**All sounds use vanilla Minecraft SoundEvents — zero copyright risk, zero missing files.**

The `SoundUtil.java` class maps every ability to appropriate vanilla sounds:

| Ability | Vanilla Sounds Used |
|---|---|
| One For All | lightning_bolt.thunder + generic.explode |
| Explosion | generic.explode + creeper.primed |
| Ice attacks | block.glass.break + block.powder_snow.step |
| Fire attacks | entity.blaze.shoot + block.fire.ambient |
| Rasengan | entity.wind_charge.wind_burst + firework_rocket.blast |
| Chidori | lightning_bolt.impact + creeper.death |
| Shadow Clone | entity.witch.ambient + entity.witch.death |
| Domain Expansion (Void) | ender_dragon.ambient + warden.roar |
| Domain Expansion (Shrine) | warden.roar + warden.sonic_boom |
| Earphone Jack | block.note_block.basedrum + warden.sonic_boom |
| Hound Dog | entity.wolf.howl + entity.wolf.growl |
| Voice/Present Mic | warden.sonic_boom + ender_dragon.growl |
| Beast | entity.polar_bear.warning + ender_dragon.growl |
| Brainwashing | entity.enderman.stare |
| Erasure | entity.enderman.stare |
| *All others* | See SoundUtil.java for full mapping |

No `.ogg` files needed. The `sounds.json` serves as documentation only.

---

## Implementation Status

| Category | Count | Status |
|---|---|---|
| Class 1-A Quirks | 20 | ✅ Fully implemented |
| Class 1-B Quirks | 19 | ✅ Fully implemented |
| Class 1-C Quirks | 1 | ✅ Fully implemented |
| USJ Teacher Quirks | 12 | ✅ Fully implemented |
| Universal Abilities | 5 | ✅ Fully implemented |
| Mana System | — | ✅ |
| Quest System | — | ✅ |
| HUD (Mana + Quirk) | — | ✅ |
| Quest Menu GUI | — | ✅ |
| Keybinds (11 keys) | — | ✅ |
| Admin Commands | — | ✅ |
| Config File | — | ✅ |
| Mixins (server+client) | — | ✅ |
| Network Packets | — | ✅ |
| Entity AI (Clones, Cannon) | — | ✅ |

**Total Java files: 100 | Total lines of code: ~9,600**

---

## Project Structure

```
superwars/src/main/java/net/samplecraft/superwars/
├── SuperwarsMain.java              ← Server mod entry point
├── SuperwarsTicker.java            ← Per-tick server handler (Mana regen, cooldowns, abilities)
│
├── ability/universal/
│   ├── UniversalAbility.java       ← Abstract base for universal abilities
│   ├── RasenganAbility.java        ← ✅ Full implementation (4 upgrade levels)
│   ├── ChidoriAbility.java         ← ✅ Full implementation
│   ├── ShadowCloneAbility.java     ← ✅ Full implementation
│   ├── InfiniteVoidAbility.java    ← ✅ Full implementation
│   └── MalevolentShrineAbility.java← ✅ Full implementation
│
├── client/
│   ├── SuperwarsClient.java        ← Client entry point, 11 keybinds registered
│   ├── ClientNetworkHandlers.java  ← S→C packet handlers
│   ├── hud/ManaHud.java            ← Blue Mana bar below hunger bar
│   ├── hud/QuirkHud.java           ← Quirk name + cooldown slots (bottom-right)
│   ├── screen/QuestMenuScreen.java ← 5-tab Quest Menu GUI
│   ├── state/ClientState.java      ← Client-side mirror data
│   └── mixin/
│       ├── InGameHudMixin.java     ← Domain Expansion white-wash overlay
│       ├── GameRendererMixin.java  ← (placeholder for future camera effects)
│       └── ClientPlayerEntityMixin.java ← Mana empty flash
│
├── command/SuperwarsCommands.java  ← /quirk /mana /mp /quest /superwars commands
│
├── component/
│   ├── ManaComponent.java          ← Persistent Mana (pool, regen, efficiency upgrades)
│   └── QuirkComponent.java         ← Persistent Quirk state (level, sub-abilities, MP, cooldowns)
│
├── config/SuperwarsConfig.java     ← All server-configurable values → config/superwars.json
│
├── entity/
│   ├── ShadowCloneEntity.java      ← AI clone (Shadow Clone Jutsu + Ectoplasm)
│   └── CannonEntity.java           ← Yaoyorozu auto-turret entity
│
├── mixin/
│   ├── ServerPlayerEntityMixin.java← Death/sleep events
│   ├── LivingEntityMixin.java      ← Mob kills, boss kills, fall damage reduction
│   └── PlayerEntityMixin.java      ← Wall-cling (Frog, Pop Off), craft events
│
├── network/
│   ├── SuperwarsNetwork.java       ← All packet IDs, S→C senders
│   └── AbilityActivationHandler.java ← C→S keybind → server ability dispatch
│
├── quest/
│   ├── Quest.java                  ← Quest data model (18 quest types)
│   └── QuestManager.java           ← Assignment, progress, refresh, streak bonuses
│
├── quirk/
│   ├── base/Quirk.java             ← Abstract Quirk base class (10 levels, sub-abilities)
│   ├── base/SubAbility.java        ← Abstract SubAbility base class
│   └── impl/                       ← 52 fully implemented Quirks (see below)
│
├── registry/
│   ├── AbilityRegistry.java        ← Universal ability registry
│   ├── QuirkRegistry.java          ← All 52 Quirk registrations
│   ├── QuestRegistry.java          ← Quest template registry
│   ├── SuperwarsComponents.java    ← Cardinal Components registration
│   ├── SuperwarsEffects.java       ← (custom status effects placeholder)
│   ├── SuperwarsEntities.java      ← ShadowClone, Cannon entity types
│   ├── SuperwarsParticles.java     ← (custom particle placeholder)
│   └── SuperwarsSounds.java        ← Vanilla sound event references
│
├── upgrade/UpgradeHandler.java     ← MP spending for Quirk/Mana/UA upgrades
│
├── util/
│   ├── CombatUtil.java             ← Damage, knockback, status effects, entity queries
│   ├── ParticleUtil.java           ← All particle spawning (sphere, ring, beam, cone, spiral)
│   └── SoundUtil.java              ← All vanilla sound mappings per ability
│
└── world/
    ├── SuperwarsWorldEvents.java   ← Block break, player join, animal events
    ├── ScheduledBlockRemover.java  ← Ice wall timed removal
    └── ScheduledErasureRemover.java← Erasure effect timed removal
```

---

## All 52 Quirks — Implementation Details

### Class 1-A (20)
| Quirk | ID | Primary Effect | Notable Features |
|---|---|---|---|
| One For All (Deku) | `one_for_all` | Green shockwave cone | Full Cowling toggle, 100% Detroit Smash |
| Explosion (Bakugo) | `explosion` | Dual orange blasts | Howitzer Impact, AP Shot, Cluster Grenade |
| Half-Cold Half-Hot (Todoroki) | `half_cold_half_hot` | Tap=Ice / Hold=Fire | Ice Barrier, Heaven-Piercing Ice Wall, Prominence Burn |
| Zero Gravity (Uraraka) | `zero_gravity` | Levitate entities | Meteora slam, Anti-Gravity Field toggle |
| Engine (Iida) | `engine` | Recipro Burst sprint | Jet Kick, Hyper Brake, Recipro Turbo |
| Frog (Asui) | `frog` | Tongue snap + pull | Wall cling passive, Grapple, Venom Spit |
| Creation (Yaoyorozu) | `creation` | Shield/Cannon/Net cycle | Insulator Suit, Ultimate Cannon turret |
| Dark Shadow (Tokoyami) | `dark_shadow` | Shadow tendrils | Light-level bonus, Ragnarök ultimate |
| Hardening (Kirishima) | `hardening` | Toggle rocky skin | Unbreakable, Red Gauntlet |
| Acid (Ashido) | `acid` | Acid cone spray | Acid Veil puddle, Supernova eruption |
| Earphone Jack (Jiro) | `earphone_jack` | Ground shockwave | Heartbeat Screech, Fortissimo sweep |
| Electrification (Kaminari) | `electrification` | Electric discharge | Overload mechanic, Indiscriminate Shock |
| Naval Laser (Aoyama) | `naval_laser` | Held laser beam | Crescent Beam, La Brava Laser |
| Invisibility (Hagakure) | `invisibility` | Full invis toggle | Warp Refraction blink, Infrared Manipulation |
| Dupli-Arms (Shoji) | `dupli_arms` | Tentacle twin-maw | Night Vision passive, Hydra Strike |
| Tail (Ojiro) | `tail` | Spinning sweep | Tornado Tail hover, Infinite Spin |
| Anivoice (Koda) | `anivoice` | Command animals | King of Beasts battalion |
| Sugar Rush (Sato) | `sugar_rush` | Strength surge toggle | Sugar item consumption, Berserk ultimate |
| Tape (Sero) | `tape` | Tape grapple/bind | Swing Shot, Tape Net, Tape Tornado |
| Pop Off (Mineta) | `pop_off` | Sticky ball throw | Wall cling passive, Pop Bomb |

### Class 1-B (19)
| Quirk | ID | Primary Effect |
|---|---|---|
| Steel (Tetsutetsu) | `steel` | Silver metallic toggle |
| Copy (Monoma) | `copy` | Touch-copy another's Quirk |
| Big Fist (Kendo) | `big_fist` | Giant palm strike |
| Vines (Shiozaki) | `vines` | Thorny vine bind |
| Softening (Honenuki) | `softening` | Quicksand ground |
| Black (Kuroiro) | `black` | Shadow merging |
| Size (Kodai) | `size` | Shrink/enlarge targets |
| Poltergeist (Yanagi) | `poltergeist` | Telekinetic throwing |
| Lizard Tail Splitter (Tokage) | `lizard_tail_splitter` | Body splitting |
| Horn Cannon (Tsunotori) | `horn_cannon` | Homing horn projectile |
| Cemedine (Bondo) | `cemedine` | Fast-hardening glue |
| Gyrate (Kaibara) | `gyrate` | Rotating drill limb |
| Razor Sharp (Kamakiri) | `razor_sharp` | Sickle blade extend |
| Weld (Awase) | `weld` | Fuse to surfaces |
| Mushroom (Komori) | `mushroom` | Spore cloud poison |
| Comic (Fukidashi) | `comic` | 3D onomatopoeia (BOOM/ZAP/WHAM) |
| Scales (Rin) | `scales` | Scale armour + reflection |
| Twin Impact (Shoda) | `twin_impact` | Double-hit 0.5s delay |
| Beast (Shishida) | `beast` | Full beast transformation |

### Class 1-C (1)
| Quirk | ID | Primary Effect |
|---|---|---|
| Brainwashing (Shinsou) | `brainwashing` | Gaze/chat trigger mind control |

### USJ Teachers (12)
| Quirk | ID | Primary Effect |
|---|---|---|
| Erasure (Aizawa) | `erasure` | LOS Quirk nullification |
| One For All (All Might) | `all_might_ofa` | United States of Smash variants |
| Black Hole (Thirteen) | `black_hole` | Fingertip void pull/disintegrate |
| Blood Control (Kan) | `blood_control` | Blood blade/shield, Sanguine Eruption |
| High Intelligence (Nezu) | `high_intelligence` | Tactical scan, Genius Protocol |
| Cement (Cementoss) | `cement` | Cement fist/wall control |
| Clones (Ectoplasm) | `clones` | Blue ecto-clone spawning |
| Homing (Snipe) | `homing` | Auto-tracking rifle shots |
| Hound Dog (Inui) | `hound_dog` | Fear howl, feral attacks |
| Somnambulist (Midnight) | `somnambulist` | Sleep-inducing mist |
| Excavation (Power Loader) | `excavation` | Earth geyser eruption |
| Voice (Present Mic) | `voice` | Sonic shockwave cone |

---

## Key Balancing Notes

- **Mana lockout threshold:** 10 Mana (prevents 1-Mana flickering)
- **All Quirk damage** passes through `SuperwarsConfig.get().quirkDamageMultiplier` (default 1.0, recommend 0.6–0.75 for PvP servers)
- **CC durations** in PvP are halved by `pvpCcDurationMultiplier` (default 0.5)
- **Domain Expansions** require 2-second hold to activate — prevents accidental triggers
- **Erasure** is a global set (`ErasureQuirk.ERASED_PLAYERS`) checked in `AbilityActivationHandler` before every activation
- **Brainwashing** tracks brainwashed players in `BrainwashingQuirk.BRAINWASHED_PLAYERS`

---

## Testing Checklist

- [ ] First join → random Quirk assigned → welcome message displayed
- [ ] F key activates primary ability → Mana consumed → cooldown starts
- [ ] Mana bar renders below hunger bar with correct value and colour
- [ ] Quirk HUD renders bottom-right with cooldown indicators
- [ ] G/H/J keys trigger sub-abilities (locked until Quirk level gate)
- [ ] V/B/N/,/. keys trigger universal abilities (locked until purchased)
- [ ] M key opens Quest Menu GUI with all 5 tabs
- [ ] Quest progress tracks (mine iron, kill mobs, etc.)
- [ ] Quest complete → MP awarded → streak tracked
- [ ] /quirk <player> <id> assigns correctly, removes old passive
- [ ] /mp give / take / set / check works
- [ ] /superwars reload changes config values without restart
- [ ] /superwars debug shows full player data
- [ ] Domain Expansion: server-wide announcement → visual → DPS tick
- [ ] Erasure: target Quirk locked, red eye glow on Aizawa
- [ ] Shadow Clone spawns correct number, AI attacks hostiles, explodes at L4
- [ ] Ice Barrier places blocks, ScheduledBlockRemover removes them after duration
- [ ] Server restart: Mana and Quirk data persist via NBT
- [ ] TPS drops below 15: particle count auto-halved
- [ ] Clone server cap respected (default 40 total)
