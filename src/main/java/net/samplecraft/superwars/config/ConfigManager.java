package net.samplecraft.superwars.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.samplecraft.superwars.SuperwarsMain;

import java.io.*;
import java.nio.file.*;

/**
 * ConfigManager — central registry for all Superwars configuration files.
 *
 * Config directory layout:
 * ┌──────────────────────────────────────────────────────────────────┐
 * │  .minecraft/config/superwars/                                   │
 * │    features.json       Toggle every major feature on/off         │
 * │    database.json       SQLite path, backup schedule, WAL mode    │
 * │    mana.json           Mana regen, pool sizes, costs             │
 * │    quirks.json         Per-quirk damage/cooldown multipliers      │
 * │    quests.json         Rewards, refresh times, streak settings    │
 * │    duels.json          Duel arena, timeout, ELO, bet limits       │
 * │    party.json          Party size, bonuses, shared mana           │
 * │    abilities.json      Universal ability unlock/upgrade costs      │
 * │    performance.json    Particles, TPS, clone caps                 │
 * │    messages.json       Every player-facing message (customisable) │
 * │    balance.json        Global damage/cooldown/MP multipliers      │
 * └──────────────────────────────────────────────────────────────────┘
 *
 * All configs:
 *   - Are generated with defaults on first run
 *   - Are hot-reloaded via /superwars reload (no server restart needed)
 *   - Are validated on load (invalid values auto-corrected with a warning)
 *   - Are fully documented with inline comments in the JSON
 *
 * Usage:
 *   ConfigManager.getFeatures().duelsEnabled
 *   ConfigManager.getDatabase().backupIntervalHours
 *   ConfigManager.getMana().baseRegenPerSecond
 */
public class ConfigManager {

    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    static final Path CONFIG_DIR = FabricLoader.getInstance()
        .getConfigDir().resolve("superwars");

    // ── Singleton instances ───────────────────────────────────────────────

    private static FeaturesConfig    features;
    private static DatabaseConfig    database;
    private static ManaConfig        mana;
    private static QuirksConfig      quirks;
    private static QuestsConfig      quests;
    private static DuelsConfig       duels;
    private static PartyConfig       party;
    private static AbilitiesConfig   abilities;
    private static PerformanceConfig performance;
    private static MessagesConfig    messages;
    private static BalanceConfig     balance;
    private static PermissionsConfig permissions;

    // ── Accessors ─────────────────────────────────────────────────────────

    public static FeaturesConfig    getFeatures()    { return features; }
    public static DatabaseConfig    getDatabase()    { return database; }
    public static ManaConfig        getMana()        { return mana; }
    public static QuirksConfig      getQuirks()      { return quirks; }
    public static QuestsConfig      getQuests()      { return quests; }
    public static DuelsConfig       getDuels()       { return duels; }
    public static PartyConfig       getParty()       { return party; }
    public static AbilitiesConfig   getAbilities()   { return abilities; }
    public static PerformanceConfig getPerformance() { return performance; }
    public static MessagesConfig    getMessages()    { return messages; }
    public static BalanceConfig     getBalance()     { return balance; }
    public static PermissionsConfig getPermissions() { return permissions; }

    // ── Load all ──────────────────────────────────────────────────────────

    public static void loadAll() {
        try { Files.createDirectories(CONFIG_DIR); } catch (IOException ignored) {}

        features    = load("features",     FeaturesConfig.class,    new FeaturesConfig());
        database    = load("database",     DatabaseConfig.class,    new DatabaseConfig());
        mana        = load("mana",         ManaConfig.class,        new ManaConfig());
        quirks      = load("quirks",       QuirksConfig.class,      new QuirksConfig());
        quests      = load("quests",       QuestsConfig.class,      new QuestsConfig());
        duels       = load("duels",        DuelsConfig.class,       new DuelsConfig());
        party       = load("party",        PartyConfig.class,       new PartyConfig());
        abilities   = load("abilities",    AbilitiesConfig.class,   new AbilitiesConfig());
        performance = load("performance",  PerformanceConfig.class, new PerformanceConfig());
        messages    = load("messages",     MessagesConfig.class,    new MessagesConfig());
        balance     = load("balance",      BalanceConfig.class,     new BalanceConfig());
        permissions = load("permissions",  PermissionsConfig.class, new PermissionsConfig());

        ConfigValidator.validate(mana, balance, quests, performance, permissions, database, party);
        // Persist normalized values so bad settings are not reintroduced on every restart.
        save("database", database);
        save("mana", mana);
        save("quests", quests);
        save("balance", balance);
        save("performance", performance);
        save("permissions", permissions);
        save("party", party);

        SuperwarsMain.LOGGER.info("[Superwars] All 12 configs loaded from {}", CONFIG_DIR);
    }

    /** Reload all configs at runtime (via /superwars reload). */
    public static void reloadAll() {
        loadAll();
        SuperwarsMain.LOGGER.info("[Superwars] All configs reloaded.");
    }

    // ── Generic load/save ─────────────────────────────────────────────────

    static <T> T load(String name, Class<T> type, T defaults) {
        Path file = CONFIG_DIR.resolve(name + ".json");
        if (!Files.exists(file)) {
            save(name, defaults);
            SuperwarsMain.LOGGER.info("[Superwars] Created config: {}.json", name);
            return defaults;
        }
        try (Reader r = new FileReader(file.toFile())) {
            T loaded = GSON.fromJson(r, type);
            if (loaded == null) {
                SuperwarsMain.LOGGER.warn("[Superwars] Empty {}.json — using defaults.", name);
                save(name, defaults);
                return defaults;
            }
            save(name, loaded); // rewrite to add any new fields from updates
            return loaded;
        } catch (Exception e) {
            SuperwarsMain.LOGGER.error("[Superwars] Failed to load {}.json: {} — using defaults.", name, e.getMessage());
            save(name, defaults);
            return defaults;
        }
    }

    static <T> void save(String name, T obj) {
        Path file = CONFIG_DIR.resolve(name + ".json");
        try (Writer w = new FileWriter(file.toFile())) {
            GSON.toJson(obj, w);
        } catch (Exception e) {
            SuperwarsMain.LOGGER.error("[Superwars] Failed to save {}.json: {}", name, e.getMessage());
        }
    }
}
