package net.samplecraft.superwars.client.particle;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.samplecraft.superwars.registry.SuperwarsParticles;

/**
 * Registers client-side particle factories.
 * Called from SuperwarsClient.onInitializeClient().
 */
@Environment(EnvType.CLIENT)
public class SuperwarsParticlesClient {

    public static void register() {
        ParticleProviderRegistry.getInstance().register(
            SuperwarsParticles.QUIRK_SPARK,
            QuirkSparkParticle.Factory::new
        );
    }
}
