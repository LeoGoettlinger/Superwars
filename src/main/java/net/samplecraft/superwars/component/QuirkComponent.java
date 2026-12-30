package net.samplecraft.superwars.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;
import net.samplecraft.superwars.registry.QuirkRegistry;
import net.samplecraft.superwars.registry.SuperwarsComponents;

import java.util.*;

/**
 * QuirkComponent — persistent player Quirk state.
 *
 * Stored via Fabric AttachmentRegistry. Serialised via CODEC.
 *
 * Fields: quirkId, quirkLevel, magicPoints,
 *         subAbilityLevels (Map), universalAbilityLevels (Map).
 *
 * Transient fields (not saved): cooldownTicks, activeToggles, activeAbilityData.
 * These reset each session which is intentional — abilities don't persist
 * across restarts.
 */
public class QuirkComponent {

    // ── Codec ─────────────────────────────────────────────────────────────
    public static final Codec<QuirkComponent> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.STRING.optionalFieldOf("quirkId", "").forGetter(c -> c.quirkId != null ? c.quirkId : ""),
            Codec.INT.fieldOf("quirkLevel").forGetter(c -> c.quirkLevel),
            Codec.INT.fieldOf("magicPoints").forGetter(c -> c.magicPoints),
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("subAbilityLevels")
                .forGetter(c -> c.subAbilityLevels),
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("universalAbilityLevels")
                .forGetter(c -> c.universalAbilityLevels)
        ).apply(instance, QuirkComponent::fromCodec)
    );

    private static QuirkComponent fromCodec(String quirkId, int level, int mp,
                                             Map<String,Integer> sub, Map<String,Integer> uni) {
        QuirkComponent c = new QuirkComponent();
        c.quirkId = quirkId.isEmpty() ? null : quirkId;
        c.setQuirkLevel(level);
        c.setMagicPoints(mp);
        c.subAbilityLevels.putAll(sub);
        c.universalAbilityLevels.putAll(uni);
        return c;
    }

    // ── Persistent state ──────────────────────────────────────────────────
    private String  quirkId;
    private int     quirkLevel   = 1;
    private int     magicPoints  = 0;
    private final Map<String,Integer> subAbilityLevels      = new LinkedHashMap<>();
    private final Map<String,Integer> universalAbilityLevels = new LinkedHashMap<>();

    // ── Transient state (not serialised) ──────────────────────────────────
    private final Map<String,Integer> cooldownTicks   = new HashMap<>();
    private final Map<String,Object>  activeAbilityData = new HashMap<>();
    private final Set<String>         activeToggles   = new HashSet<>();

    public QuirkComponent() {}

    // ── Cooldowns ─────────────────────────────────────────────────────────
    public void tickCooldowns() {
        cooldownTicks.replaceAll((k, v) -> Math.max(0, v - 1));
    }

    public void tickActiveAbilities(ServerPlayer player) {
        Quirk q = getQuirk();
        if (q != null) q.tickActive(player, this);
    }

    public boolean isOnCooldown(String key) {
        return cooldownTicks.getOrDefault(key, 0) > 0;
    }

    public void setCooldown(String key, int ticks) {
        cooldownTicks.put(key, Math.max(0, ticks));
    }

    public int getCooldownTicks(String key) {
        return cooldownTicks.getOrDefault(key, 0);
    }

    // ── Toggles ───────────────────────────────────────────────────────────
    public boolean isToggleActive(String key)       { return activeToggles.contains(key); }
    public void    setToggle(String key, boolean on) { if (on) activeToggles.add(key); else activeToggles.remove(key); }
    public void    toggleAbility(String key)         { if (!activeToggles.remove(key)) activeToggles.add(key); }

    // ── Quirk ─────────────────────────────────────────────────────────────
    public Quirk  getQuirk()   { return quirkId != null ? QuirkRegistry.get(quirkId) : null; }
    public String getQuirkId() { return quirkId; }

    public void setQuirk(String id) {
        this.quirkId = id;
        this.quirkLevel = 1;
        this.subAbilityLevels.clear();
        this.cooldownTicks.clear();
        this.activeToggles.clear();
        this.activeAbilityData.clear();
    }

    public int     getQuirkLevel()              { return quirkLevel; }
    public boolean canLevelUp()                  { return quirkLevel < 10; }
    public void    setQuirkLevel(int lv)         { this.quirkLevel = Math.min(10, Math.max(1, lv)); }

    // ── Sub-abilities ─────────────────────────────────────────────────────
    public int     getSubAbilityLevel(String id)   { return subAbilityLevels.getOrDefault(id, 0); }
    public void    setSubAbilityLevel(String id, int lv) { subAbilityLevels.put(id, lv); }
    public boolean isSubAbilityUnlocked(String id)  { return getSubAbilityLevel(id) >= 1; }

    public List<SubAbility> getAvailableSubAbilities() {
        Quirk q = getQuirk();
        if (q == null) return Collections.emptyList();
        List<SubAbility> out = new ArrayList<>();
        for (SubAbility sa : q.getSubAbilities())
            if (quirkLevel >= sa.getRequiredLevel()) out.add(sa);
        return out;
    }

    // ── Universal abilities ───────────────────────────────────────────────
    public int     getUniversalAbilityLevel(String id)         { return universalAbilityLevels.getOrDefault(id, 0); }
    public void    setUniversalAbilityLevel(String id, int lv) { universalAbilityLevels.put(id, lv); }
    public boolean isUniversalAbilityUnlocked(String id)        { return getUniversalAbilityLevel(id) >= 1; }
    public Map<String,Integer> getUniversalAbilityLevels()      { return Collections.unmodifiableMap(universalAbilityLevels); }

    // ── Magic Points ──────────────────────────────────────────────────────
    public int  getMagicPoints()         { return magicPoints; }
    public void addMagicPoints(int n) {
        long adjusted = (long) magicPoints + n;
        this.magicPoints = (int) Math.max(0L, Math.min(Integer.MAX_VALUE, adjusted));
    }
    public boolean spendMagicPoints(int n) { if (n < 0 || magicPoints < n) return false; magicPoints -= n; return true; }
    public void setMagicPoints(int n)    { this.magicPoints = Math.max(0, n); }

    // ── Active ability data ───────────────────────────────────────────────
    public void   setActiveData(String key, Object val)   { activeAbilityData.put(key, val); }
    public Object getActiveData(String key)                { return activeAbilityData.get(key); }
    public float  getActiveFloat(String key) {
        Object value = activeAbilityData.get(key);
        return value instanceof Number number ? number.floatValue() : 0f;
    }
    public double getActiveDouble(String key) {
        Object value = activeAbilityData.get(key);
        return value instanceof Number number ? number.doubleValue() : 0d;
    }
    public int    getActiveInt(String key) {
        Object value = activeAbilityData.get(key);
        return value instanceof Number number ? number.intValue() : 0;
    }
    public void   clearActiveData(String key)              { activeAbilityData.remove(key); }

    // ── Static accessor ───────────────────────────────────────────────────
    public static QuirkComponent get(Player player) {
        return SuperwarsComponents.getQuirk(player);
    }
}
