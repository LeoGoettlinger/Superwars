package net.samplecraft.superwars.admin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Selection policy for random Quirk assignment. */
final class QuirkBanPolicy {
    private QuirkBanPolicy() {}

    static String selectUnbanned(Collection<String> allIds, Set<String> banned, Random random) {
        if (allIds == null || banned == null || random == null) return null;
        List<String> available = new ArrayList<>();
        for (String id : allIds) {
            if (id != null && !id.isBlank() && !banned.contains(id)) available.add(id);
        }
        return available.isEmpty() ? null : available.get(random.nextInt(available.size()));
    }
}
