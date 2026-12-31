package net.samplecraft.superwars.quest;

/**
 * Represents a single quest instance for a player.
 * Tracks progress toward its goal.
 */
public class Quest {

    public enum Category { COMBAT, EXPLORATION, FARMING, BOSS, SOCIAL }
    public enum Type {
        DEAL_QUIRK_DAMAGE,       // track damage dealt with Quirk
        KILL_MOBS_WITH_QUIRK,    // kill X mobs using Quirk
        HIT_PLAYER_WITH_UA,      // hit another player with universal ability
        USE_SUB_ABILITIES,       // use X sub-abilities in one session
        TRAVEL_BLOCKS,           // travel X blocks
        VISIT_BIOMES,            // visit X different biomes
        USE_QUIRK_UNDERGROUND,   // use Quirk at Y < 30
        REACH_HIGH_ALTITUDE,     // reach Y > 180
        MINE_IRON,               // mine X iron ore
        HARVEST_CROPS,           // harvest X crops
        CRAFT_ITEMS,             // craft X items
        SMELT_ITEMS,             // smelt X items
        KILL_ELDER_GUARDIAN,     // kill elder guardian
        SURVIVE_RAID,            // survive a raid
        DEFEAT_WARDEN,           // defeat a warden
        TRADE_PLAYER,            // trade with a player
        HEAL_PLAYER,             // heal another player
        PARTICIPATE_DUEL         // duel another player
    }

    private final String id;
    private final String displayName;
    private final String description;
    private final Type type;
    private final Category category;
    private final int target;       // goal amount
    private int progress;
    private final int rewardMp;
    private final boolean weekly;
    private boolean complete;

    public Quest(String id, String displayName, String description, Type type, Category category,
                 int target, int rewardMp, boolean weekly) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.type = type;
        this.category = category;
        this.target = Math.max(1, target);
        this.progress = 0;
        this.rewardMp = Math.max(0, rewardMp);
        this.weekly = weekly;
        this.complete = false;
    }

    /** Increment progress. Returns true if this completion tipped the quest to complete. */
    public boolean addProgress(int amount) {
        if (complete || amount <= 0) return false;
        progress = (int) Math.min((long) target, (long) progress + amount);
        if (progress >= target) {
            complete = true;
            return true;
        }
        return false;
    }

    public String getId()          { return id; }
    public String getDisplayName() { return displayName; }
    public String getDescription() { return description; }
    public Type getType()          { return type; }
    public Category getCategory()  { return category; }
    public int getTarget()         { return target; }
    public int getProgress()       { return progress; }
    public int getRewardMp()       { return rewardMp; }
    public boolean isComplete()    { return complete; }
    public boolean isWeekly()      { return weekly; }

    public float getProgressPercent() { return target > 0 ? (float)progress / target : 0; }

    // For serialization; keep persisted state within the same invariants as live progress.
    public void setProgress(int p) {
        if (complete) {
            progress = target;
            return;
        }
        progress = Math.max(0, Math.min(target, p));
        if (progress >= target) complete = true;
    }

    public void setComplete(boolean c) {
        complete = c || progress >= target;
        if (complete) progress = target;
    }
}
