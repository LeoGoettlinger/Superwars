package net.samplecraft.superwars.config;

import net.samplecraft.superwars.SuperwarsMain;

/**
 * SuperwarsConfig — compatibility facade over the new multi-file ConfigManager.
 *
 * This class is kept as a thin wrapper so that all existing code that calls
 * SuperwarsConfig.get().someField continues to work without changes.
 * New code should use ConfigManager directly for clarity.
 *
 * All values now delegate to the appropriate config sub-file:
 *   Features  → ConfigManager.getFeatures()
 *   Database  → ConfigManager.getDatabase()
 *   Mana      → ConfigManager.getMana()
 *   Balance   → ConfigManager.getBalance()
 *   Quests    → ConfigManager.getQuests()
 *   Duels     → ConfigManager.getDuels()
 *   Party     → ConfigManager.getParty()
 *   Abilities → ConfigManager.getAbilities()
 *   Perf      → ConfigManager.getPerformance()
 *   Messages  → ConfigManager.getMessages()
 */
public class SuperwarsConfig {

    private static final SuperwarsConfig INSTANCE = new SuperwarsConfig();

    public static SuperwarsConfig get() { return INSTANCE; }

    // ── Load / Reload ─────────────────────────────────────────────────────

    public static void load() {
        ConfigManager.loadAll();
        SuperwarsMain.LOGGER.info("[Superwars] Configuration loaded ({} files).", 11);
    }

    public static void reload() {
        ConfigManager.reloadAll();
    }

    public static void save() {
        // Config is auto-saved by ConfigManager on load — no explicit save needed
    }

    // ════════════════════════════════════════════════════════════════════
    //  FEATURE TOGGLES (delegated to features.json)
    // ════════════════════════════════════════════════════════════════════

    public boolean modEnabled                 = true;
    public boolean randomQuirkOnFirstJoin;
    public boolean opAssignOnly;
    public boolean sleepRestoresMana;

    // ════════════════════════════════════════════════════════════════════
    //  MANA (delegated to mana.json)
    // ════════════════════════════════════════════════════════════════════

    public float baseMaxMana;
    public float baseRegenPerSecond;
    public float regenPauseAfterAbilitySeconds;
    public boolean regenHalfWhileDamaged;
    public float manaDeathThreshold;
    public float manaOnRespawnPercent;

    // ════════════════════════════════════════════════════════════════════
    //  BALANCE (delegated to balance.json)
    // ════════════════════════════════════════════════════════════════════

    public float quirkDamageMultiplier;
    public float universalAbilityDamageMultiplier;
    public float cooldownMultiplier;
    public float pvpCcDurationMultiplier;
    public float mpMultiplier;

    // ════════════════════════════════════════════════════════════════════
    //  PERFORMANCE (delegated to performance.json)
    // ════════════════════════════════════════════════════════════════════

    public int    maxParticlesPerEffect;
    public double reduceParticlesOnTpsBelow;
    public float  particleReductionFactor;
    public int    maxClonesPerPlayer;
    public int    maxClonesServerTotal;
    public int    maxTrainingDummiesPerPlayer;
    public int    maxTrainingDummiesServer;

    // ════════════════════════════════════════════════════════════════════
    //  QUESTS (delegated to quests.json)
    // ════════════════════════════════════════════════════════════════════

    public int    dailyQuestCount;
    public int    weeklyQuestCount;
    public String dailyResetTimeUtc;
    public String weeklyResetDay;
    public int    streakBonusMp;
    public int    streakRequiredDays;

    // ════════════════════════════════════════════════════════════════════
    //  DUELS (delegated to duels.json)
    // ════════════════════════════════════════════════════════════════════

    public int    duelWinMp;
    public int    duelLoseMp;
    public int    duelMaxDurationSeconds;
    public int    duelEloKFactor = 32;
    public int    duelEloStartingValue = 1000;
    public int    duelEloMinimum = 0;
    public double duelArenaPos1X;
    public double duelArenaPos1Y;
    public double duelArenaPos1Z;
    public double duelArenaPos2X;
    public double duelArenaPos2Y;
    public double duelArenaPos2Z;

    // ════════════════════════════════════════════════════════════════════
    //  PARTY (delegated to party.json)
    // ════════════════════════════════════════════════════════════════════

    public int   maxPartySize;
    public int   partyMpBonusPerMemberPercent;

    // ════════════════════════════════════════════════════════════════════
    //  BRAINWASH (still in features.json)
    // ════════════════════════════════════════════════════════════════════

    public boolean useChatTrigger    = true;
    public boolean useGazeLock       = false;
    public float   gazeLockSeconds   = 2.0f;
    public boolean infiniteVoidAffectsPlayers   = true;
    public boolean malevolentShrineAffectsPlayers = true;
    public boolean domainVsDomainFirstWins      = true;

    // ════════════════════════════════════════════════════════════════════
    //  PERMISSIONS
    // ════════════════════════════════════════════════════════════════════

    public int opLevelRequired = 2;

    // ════════════════════════════════════════════════════════════════════
    //  SYNC from ConfigManager (call after loadAll())
    // ════════════════════════════════════════════════════════════════════

    /**
     * Called after ConfigManager.loadAll() to populate the legacy fields
     * so existing code using SuperwarsConfig.get().someField continues working.
     */
    public static void sync() {
        SuperwarsConfig c = INSTANCE;
        FeaturesConfig    f = ConfigManager.getFeatures();
        ManaConfig        m = ConfigManager.getMana();
        BalanceConfig     b = ConfigManager.getBalance();
        PerformanceConfig p = ConfigManager.getPerformance();
        QuestsConfig      q = ConfigManager.getQuests();
        DuelsConfig       d = ConfigManager.getDuels();
        PartyConfig       pa= ConfigManager.getParty();
        PermissionsConfig permissions = ConfigManager.getPermissions();

        c.modEnabled                      = f.modEnabled;
        c.randomQuirkOnFirstJoin          = f.autoAssignQuirkOnJoin;
        c.opAssignOnly                    = f.opOnlyQuirkAssignment;
        c.sleepRestoresMana               = f.sleepRestoresMana;

        c.baseMaxMana                     = m.baseMaxMana;
        c.baseRegenPerSecond              = m.baseRegenPerSecond;
        c.regenPauseAfterAbilitySeconds   = m.regenPauseAfterAbilitySeconds;
        c.regenHalfWhileDamaged           = m.halveRegenWhileDamaged;
        c.manaDeathThreshold              = m.lockoutThreshold;
        c.manaOnRespawnPercent            = m.respawnRestorePercent;

        c.quirkDamageMultiplier           = b.quirkDamageMultiplier;
        c.universalAbilityDamageMultiplier= b.universalAbilityDamageMultiplier;
        c.cooldownMultiplier              = b.cooldownMultiplier;
        c.pvpCcDurationMultiplier         = b.pvpCcDurationMultiplier;
        c.mpMultiplier                    = b.mpRewardMultiplier;

        c.maxParticlesPerEffect           = p.maxParticlesPerEffect;
        c.reduceParticlesOnTpsBelow       = p.particleReductionTpsThreshold;
        c.particleReductionFactor         = p.particleReductionFactor;
        c.maxClonesPerPlayer              = p.maxClonesPerPlayer;
        c.maxClonesServerTotal            = p.maxClonesServerTotal;
        c.maxTrainingDummiesPerPlayer     = p.maxTrainingDummiesPerPlayer;
        c.maxTrainingDummiesServer        = p.maxTrainingDummiesServerTotal;

        c.dailyQuestCount                 = q.dailyQuestCount;
        c.weeklyQuestCount                = q.weeklyQuestCount;
        c.dailyResetTimeUtc               = q.dailyResetTimeUtc;
        c.weeklyResetDay                  = q.weeklyResetDay;
        c.streakBonusMp                   = q.streakBonusMp;
        c.streakRequiredDays              = q.streakRequiredDays;

        c.duelWinMp                       = d.winMpReward;
        c.duelLoseMp                      = d.loseMpReward;
        c.duelMaxDurationSeconds          = d.maxDurationSeconds;
        c.duelEloKFactor                   = d.eloKFactor;
        c.duelEloStartingValue             = d.eloStartingValue;
        c.duelEloMinimum                   = d.eloMinimum;
        c.duelArenaPos1X                  = d.arenaPos1X;
        c.duelArenaPos1Y                  = d.arenaPos1Y;
        c.duelArenaPos1Z                  = d.arenaPos1Z;
        c.duelArenaPos2X                  = d.arenaPos2X;
        c.duelArenaPos2Y                  = d.arenaPos2Y;
        c.duelArenaPos2Z                  = d.arenaPos2Z;

        c.maxPartySize                    = pa.maxPartySize;
        c.partyMpBonusPerMemberPercent    = pa.mpBonusPercentPerMember;
        c.opLevelRequired                 = permissions.defaultAdminOpLevel;
    }
}
