package net.samplecraft.superwars.training;

/**
 * Defines the preset types for Training Dummies.
 *
 * Each type has:
 *   - maxHp:       starting health (hearts × 2 = raw HP)
 *   - armour:      damage reduction factor (0.0 = none, 0.5 = 50% reduction)
 *   - speed:       movement speed (0 = stationary, >0 = moves)
 *   - attackDmg:   damage the dummy deals back (0 = passive)
 *   - attackRate:  ticks between dummy attacks (0 = never)
 *   - movementMode: how the dummy moves
 *   - nameColour:  display colour for the label
 *   - displayName: shown in game
 *   - description: shown in /training list
 */
public enum TrainingDummyType {

    //  name,          maxHP,  armour,  speed,  atkDmg, atkRate, mode,              colour,  displayName,          desc
    STANDARD         (200f,  0.00f,  0.0f,  0f,    0,    MovementMode.STATIONARY, "§f",  "Standard",           "100♥ HP, no armour, stationary, passive"),
    ARMOURED         (200f,  0.40f,  0.0f,  0f,    0,    MovementMode.STATIONARY, "§7",  "Armoured",           "100♥ HP, 40% armour — test armour-pierce"),
    GLASS_CANNON     (40f,   0.00f,  0.0f,  0f,    0,    MovementMode.STATIONARY, "§c",  "Glass Cannon",       "20♥ HP, no armour — combos & kill-tracking"),
    BEHEMOTH         (1000f, 0.60f,  0.0f,  0f,    0,    MovementMode.STATIONARY, "§8",  "Behemoth",           "500♥ HP, 60% armour — endurance testing"),
    MOVING           (200f,  0.00f,  0.2f,  0f,    0,    MovementMode.RANDOM,     "§e",  "Moving Target",      "100♥ HP, moves randomly — test aim & tracking"),
    PATROL           (200f,  0.00f,  0.15f, 0f,    0,    MovementMode.PATROL,     "§b",  "Patrol",             "100♥ HP, patrols a fixed route"),
    AGGRESSIVE       (200f,  0.00f,  0.25f, 3f,    40,   MovementMode.CHASE,      "§4",  "Aggressive",         "100♥ HP, chases you and deals 1.5♥ damage — full combat sim"),
    BERSERKER        (200f,  0.20f,  0.35f, 6f,    20,   MovementMode.CHASE,      "§c",  "Berserker",          "100♥ HP, 20% armour, fast and hits hard — extreme challenge"),
    SPEED_TRIAL      (200f,  0.00f,  0.45f, 0f,    0,    MovementMode.ZIGZAG,     "§a",  "Speed Trial",        "100♥ HP, zigzag movement — reaction and speed test"),
    BOSS             (4000f, 0.70f,  0.2f,  8f,    30,   MovementMode.CHASE,      "§6",  "Boss",               "2000♥ HP, 70% armour — the ultimate stress test");

    public enum MovementMode { STATIONARY, RANDOM, PATROL, CHASE, ZIGZAG }

    public final float        maxHp;
    public final float        armour;
    public final float        speed;
    public final float        attackDmg;
    public final int          attackRateTicks;
    public final MovementMode movementMode;
    public final String       nameColour;
    public final String       displayName;
    public final String       description;

    TrainingDummyType(float maxHp, float armour, float speed, float attackDmg,
                       int attackRateTicks, MovementMode movementMode,
                       String nameColour, String displayName, String description) {
        this.maxHp           = maxHp;
        this.armour          = armour;
        this.speed           = speed;
        this.attackDmg       = attackDmg;
        this.attackRateTicks = attackRateTicks;
        this.movementMode    = movementMode;
        this.nameColour      = nameColour;
        this.displayName     = displayName;
        this.description     = description;
    }

    public static TrainingDummyType fromString(String name) {
        try { return TrainingDummyType.valueOf(name.toUpperCase()); }
        catch (Exception e) { return STANDARD; }
    }
}
