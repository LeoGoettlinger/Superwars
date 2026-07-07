package net.samplecraft.superwars.registry;

import net.samplecraft.superwars.ability.universal.*;

import java.util.*;

/** Registry for all Universal Abilities. */
public class AbilityRegistry {

    private static final Map<String, UniversalAbility> REGISTRY = new LinkedHashMap<>();

    public static void register() {
        reg(new RasenganAbility());
        reg(new ChidoriAbility());
        reg(new ShadowCloneAbility());
        reg(new InfiniteVoidAbility());
        reg(new MalevolentShrineAbility());
    }

    private static void reg(UniversalAbility a) { REGISTRY.put(a.getId(), a); }

    public static UniversalAbility get(String id) { return REGISTRY.get(id); }
    public static Collection<UniversalAbility> getAll() { return Collections.unmodifiableCollection(REGISTRY.values()); }
    public static List<String> getAllIds() { return new ArrayList<>(REGISTRY.keySet()); }
}
