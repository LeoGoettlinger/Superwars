package net.samplecraft.superwars.party;

import java.util.Locale;

/** Configurable allowlist for quest progress shared with party members. */
final class PartyQuestPolicy {
    private static final String[] DEFAULT_SHARED_TYPES = {
        "KILL_ELDER_GUARDIAN", "DEFEAT_WARDEN", "SURVIVE_RAID", "KILL_MOBS_WITH_QUIRK"
    };

    private PartyQuestPolicy() {}

    static boolean isShareable(String questType, String[] configuredTypes) {
        if (questType == null || questType.isBlank()) return false;
        String normalizedType = questType.trim().toUpperCase(Locale.ROOT);
        String[] types = configuredTypes == null ? DEFAULT_SHARED_TYPES : configuredTypes;
        for (String configuredType : types) {
            if (configuredType != null
                    && normalizedType.equals(configuredType.trim().toUpperCase(Locale.ROOT))) return true;
        }
        return false;
    }
}
