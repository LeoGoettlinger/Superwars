package net.samplecraft.superwars.registry;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.samplecraft.superwars.SuperwarsMain;

/**
 * Registers custom particle types for Superwars.
 *
 * Currently registered:
 *   superwars:quirk_spark  — bright coloured spark with fade tail
 *
 * Client-side factory registration is done in SuperwarsClient via
 * ClientParticleCallback (see SuperwarsParticlesClient).
 *
 * Usage in server-side code (ParticleUtil):
 *   world.sendParticles(SuperwarsParticles.QUIRK_SPARK, x, y, z,
 *       count, r, g, b, 0.05);
 * Where r/g/b (0.0–1.0) set the spark colour.
 */
public class SuperwarsParticles {

    public static SimpleParticleType QUIRK_SPARK;

    public static void register() {
        QUIRK_SPARK = Registry.register(
            BuiltInRegistries.PARTICLE_TYPE,
            Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "quirk_spark"),
            FabricParticleTypes.simple(true)
        );
        SuperwarsMain.LOGGER.info("[Superwars] Custom particle types registered.");
    }
}
