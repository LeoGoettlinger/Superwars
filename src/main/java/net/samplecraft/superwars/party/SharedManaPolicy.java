package net.samplecraft.superwars.party;

/** Distributes a shared absolute Mana total without exceeding individual pool capacities. */
final class SharedManaPolicy {
    private SharedManaPolicy() {}

    static float[] distribute(double totalMana, float[] maximumMana) {
        if (maximumMana == null) return new float[0];
        float[] distributed = new float[maximumMana.length];
        boolean[] active = new boolean[maximumMana.length];
        int activeCount = 0;
        double totalCapacity = 0;
        for (int i = 0; i < maximumMana.length; i++) {
            float max = maximumMana[i];
            if (Float.isFinite(max) && max > 0f) {
                active[i] = true;
                activeCount++;
                totalCapacity += max;
            }
        }
        if (activeCount == 0 || !Double.isFinite(totalMana) || totalMana <= 0d) return distributed;

        double remaining = Math.min(totalMana, totalCapacity);
        while (activeCount > 0) {
            double equalShare = remaining / activeCount;
            boolean cappedAny = false;
            for (int i = 0; i < maximumMana.length; i++) {
                if (active[i] && maximumMana[i] <= equalShare) {
                    distributed[i] = maximumMana[i];
                    remaining -= maximumMana[i];
                    active[i] = false;
                    activeCount--;
                    cappedAny = true;
                }
            }
            if (!cappedAny) {
                for (int i = 0; i < maximumMana.length; i++) {
                    if (active[i]) distributed[i] = (float) equalShare;
                }
                break;
            }
        }
        return distributed;
    }
}
