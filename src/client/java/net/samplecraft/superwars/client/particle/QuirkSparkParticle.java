package net.samplecraft.superwars.client.particle;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/**
 * QuirkSparkParticle — a fast, bright spark with a coloured fade tail.
 *
 * Used by the ManaHud empty-flash and for Quirk activation visual bursts
 * that need to look distinct from vanilla particles.
 *
 * Properties:
 *  - Spawns as a bright dot, expands slightly, then fades to transparent
 *  - Moves upward with slight gravity
 *  - Lifetime: 8–15 ticks
 *  - Colour: set per-spawn by the SpawnFactory (r, g, b speed values)
 *
 * Factory registered as: superwars:quirk_spark
 */
@Environment(EnvType.CLIENT)
public class QuirkSparkParticle extends SingleQuadParticle {

    private final float initialScale;

    protected QuirkSparkParticle(ClientLevel world, double x, double y, double z,
                                  double vx, double vy, double vz,
                                  SpriteSet sprites, RandomSource random) {
        super(world, x, y, z, sprites.get(random));

        // Colour from velocity channels (re-used as RGB hint 0-1)
        this.rCol = (float) Math.max(0.1, Math.abs(vx));
        this.gCol = (float) Math.max(0.1, Math.abs(vy));
        this.bCol = (float) Math.max(0.1, Math.abs(vz));
        this.alpha = 1.0f;

        this.lifetime = 8 + random.nextInt(8);
        this.quadSize = 0.05f + random.nextFloat() * 0.08f;
        this.initialScale = this.quadSize;

        this.gravity = -0.02f; // floats upward
        this.hasPhysics = false;

        this.xd = (random.nextDouble() - 0.5) * 0.04;
        this.yd = random.nextDouble() * 0.06 + 0.01;
        this.zd = (random.nextDouble() - 0.5) * 0.04;
    }

    @Override
    protected ParticleRenderType getLayer() {
        return ParticleRenderType.SINGLE_QUADS;
    }

    @Override
    public void tick() {
        super.tick();
        // Fade alpha and shrink scale over lifetime
        float ageFraction = (float) this.age / this.lifetime;
        this.alpha = Math.max(0f, 1f - ageFraction * ageFraction);
        this.quadSize = this.initialScale * (1f - ageFraction * 0.5f);
    }

    /** Factory registered in SuperwarsParticles. */
    @Environment(EnvType.CLIENT)
    public static class Factory implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Factory(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel world,
                               double x, double y, double z,
                               double vx, double vy, double vz, RandomSource random) {
            return new QuirkSparkParticle(world, x, y, z, vx, vy, vz, sprites, random);
        }
    }
}
