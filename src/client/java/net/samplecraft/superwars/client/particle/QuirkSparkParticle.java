package net.samplecraft.superwars.client.particle;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.SimpleParticleType;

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
public class QuirkSparkParticle extends TextureSheetParticle {

    private final float initialScale;

    protected QuirkSparkParticle(ClientLevel world, double x, double y, double z,
                                  double vx, double vy, double vz,
                                  SpriteSet sprites) {
        super(world, x, y, z, vx, vy, vz);
        this.setSpriteForAge(sprites);

        // Colour from velocity channels (re-used as RGB hint 0-1)
        this.red   = (float) Math.max(0.1, Math.abs(vx));
        this.green = (float) Math.max(0.1, Math.abs(vy));
        this.blue  = (float) Math.max(0.1, Math.abs(vz));
        this.alpha = 1.0f;

        this.maxAge      = 8 + world.random.nextInt(8);
        this.scale       = 0.05f + world.random.nextFloat() * 0.08f;
        this.initialScale = this.scale;

        this.gravityStrength = -0.02f; // floats upward
        this.collidesWithWorld = false;

        this.velocityX = (world.random.nextDouble() - 0.5) * 0.04;
        this.velocityY = world.random.nextDouble() * 0.06 + 0.01;
        this.velocityZ = (world.random.nextDouble() - 0.5) * 0.04;
    }

    @Override
    public void tick() {
        super.tick();
        // Fade alpha and shrink scale over lifetime
        float ageFraction = (float) this.tickCount / this.maxAge;
        this.alpha = Math.max(0f, 1f - ageFraction * ageFraction);
        this.scale = this.initialScale * (1f - ageFraction * 0.5f);
        this.setSpriteForAge(null);
    }

    @Override
    public ParticleRenderType getType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    /** Factory registered in SuperwarsParticles. */
    @Environment(EnvType.CLIENT)
    public static class Factory implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Factory(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle create(SimpleParticleType type, ClientLevel world,
                               double x, double y, double z,
                               double vx, double vy, double vz) {
            return new QuirkSparkParticle(world, x, y, z, vx, vy, vz, sprites);
        }
    }
}
