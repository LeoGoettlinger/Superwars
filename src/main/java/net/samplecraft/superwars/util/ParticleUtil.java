package net.samplecraft.superwars.util;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.samplecraft.superwars.config.SuperwarsConfig;
import net.samplecraft.superwars.util.TpsMonitor;

import java.util.Random;

/**
 * Server-side particle spawning utilities.
 * Automatically respects the particle count cap from config.
 * All methods are called on the server and sent to nearby clients.
 */
public class ParticleUtil {

    private static final Random RANDOM = new Random();

    private static int cap() {
        return TpsMonitor.scaleParticleCount(SuperwarsConfig.get().maxParticlesPerEffect);
    }

    /** Spawn a sphere of particles around a position. */
    public static void sphere(ServerLevel world, Vec3 center, double radius, int count,
                               ParticleOptions particle) {
        count = Math.min(count, cap());
        for (int i = 0; i < count; i++) {
            double theta = RANDOM.nextDouble() * 2 * Math.PI;
            double phi = Math.acos(1 - 2 * RANDOM.nextDouble());
            double x = center.x + radius * Math.sin(phi) * Math.cos(theta);
            double y = center.y + radius * Math.sin(phi) * Math.sin(theta);
            double z = center.z + radius * Math.cos(phi);
            world.sendParticles(particle, x, y, z, 1, 0, 0, 0, 0);
        }
    }

    /** Spawn a ring of particles at a given height. */
    public static void ring(ServerLevel world, Vec3 center, double radius, int count,
                             ParticleOptions particle, double yOffset) {
        count = Math.min(count, cap());
        for (int i = 0; i < count; i++) {
            double angle = (2 * Math.PI * i) / count;
            double x = center.x + radius * Math.cos(angle);
            double z = center.z + radius * Math.sin(angle);
            world.sendParticles(particle, x, center.y + yOffset, z, 1, 0, 0.05, 0, 0.01);
        }
    }

    /** Spawn expanding concentric rings (shockwave effect). */
    public static void shockwave(ServerLevel world, Vec3 center, double maxRadius, int rings,
                                  ParticleOptions particle) {
        for (int r = 1; r <= rings; r++) {
            double radius = (maxRadius / rings) * r;
            ring(world, center, radius, Math.min(30, cap() / rings), particle, 0.1);
        }
    }

    /** Spawn particles along a line (beam effect). */
    public static void beam(ServerLevel world, Vec3 start, Vec3 end, double spacing,
                             ParticleOptions particle) {
        Vec3 dir = end.subtract(start).normalize();
        double length = start.distanceTo(end);
        int steps = (int) Math.min(length / spacing, cap());
        for (int i = 0; i < steps; i++) {
            Vec3 pos = start.add(dir.scale(i * spacing));
            world.sendParticles(particle, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        }
    }

    /** Spawn spiral particles rising from a position (One For All, Rasengan). */
    public static void risingSpiral(ServerLevel world, Vec3 center, double radius, int count,
                                     ParticleOptions particle, double heightRange) {
        count = Math.min(count, cap());
        for (int i = 0; i < count; i++) {
            double angle = (2 * Math.PI * i) / count * 3; // triple helix
            double height = (heightRange * i) / count;
            double x = center.x + radius * Math.cos(angle);
            double z = center.z + radius * Math.sin(angle);
            world.sendParticles(particle, x, center.y + height, z, 1, 0, 0.05, 0, 0.02);
        }
    }

    /** Dust particle with RGB colour. */
    public static ParticleOptions dust(float r, float g, float b, float size) {
        return new DustParticleOptions((0xFF000000 | ((int)(r*255) << 16) | ((int)(g*255) << 8) | (int)(b*255)), size);
    }

    /** Spawn a burst of particles in all directions (explosion-like). */
    public static void burst(ServerLevel world, Vec3 center, int count, ParticleOptions particle,
                              double speed) {
        count = Math.min(count, cap());
        for (int i = 0; i < count; i++) {
            double vx = (RANDOM.nextDouble() - 0.5) * 2 * speed;
            double vy = (RANDOM.nextDouble() - 0.5) * 2 * speed;
            double vz = (RANDOM.nextDouble() - 0.5) * 2 * speed;
            world.sendParticles(particle, center.x, center.y, center.z, 1, vx, vy, vz, 0);
        }
    }

    /** Spawn particles on/around a player body outline. */
    public static void playerAura(ServerLevel world, ServerPlayer player, ParticleOptions particle,
                                   int count) {
        Vec3 pos = player.position();
        count = Math.min(count, cap());
        for (int i = 0; i < count; i++) {
            double ox = (RANDOM.nextDouble() - 0.5) * 0.6;
            double oy = RANDOM.nextDouble() * 2.0;
            double oz = (RANDOM.nextDouble() - 0.5) * 0.6;
            world.sendParticles(particle, pos.x + ox, pos.y + oy, pos.z + oz,
                1, 0, 0.02, 0, 0);
        }
    }

    /** Spawn electric arcs between two points. */
    public static void electricArc(ServerLevel world, Vec3 from, Vec3 to, int segments,
                                    ParticleOptions particle) {
        Vec3 dir = to.subtract(from);
        for (int i = 0; i <= segments; i++) {
            double t = (double) i / segments;
            Vec3 base = from.add(dir.scale(t));
            double jitter = 0.3;
            double ox = (RANDOM.nextDouble() - 0.5) * jitter;
            double oy = (RANDOM.nextDouble() - 0.5) * jitter;
            double oz = (RANDOM.nextDouble() - 0.5) * jitter;
            world.sendParticles(particle, base.x + ox, base.y + oy, base.z + oz, 1, 0, 0, 0, 0);
        }
    }

    /** Cone of particles in a direction. */
    public static void cone(ServerLevel world, Vec3 origin, Vec3 direction, double length,
                             double angle, int count, ParticleOptions particle) {
        count = Math.min(count, cap());
        Vec3 norm = direction.normalize();
        for (int i = 0; i < count; i++) {
            double t = RANDOM.nextDouble() * length;
            double spread = Math.tan(Math.toRadians(angle)) * t;
            Vec3 perp1 = norm.cross(new Vec3(0, 1, 0)).normalize();
            Vec3 perp2 = norm.cross(perp1);
            double a = RANDOM.nextDouble() * 2 * Math.PI;
            Vec3 offset = perp1.scale(Math.cos(a) * spread).add(perp2.scale(Math.sin(a) * spread));
            Vec3 pos = origin.add(norm.scale(t)).add(offset);
            world.sendParticles(particle, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        }
    }

    /** Ground cracks — dark fissure effect (Domain Expansion Malevolent Shrine). */
    public static void groundCracks(ServerLevel world, Vec3 center, double radius, int count) {
        ParticleOptions smoke = ParticleTypes.LARGE_SMOKE;
        ParticleOptions fire = ParticleTypes.SOUL_FIRE_FLAME;
        count = Math.min(count, cap());
        for (int i = 0; i < count; i++) {
            double angle = RANDOM.nextDouble() * 2 * Math.PI;
            double r = RANDOM.nextDouble() * radius;
            double x = center.x + r * Math.cos(angle);
            double z = center.z + r * Math.sin(angle);
            world.sendParticles(smoke, x, center.y + 0.1, z, 1, 0, 0.05, 0, 0);
            if (RANDOM.nextFloat() < 0.3f) {
                world.sendParticles(fire, x, center.y + 0.1, z, 1, 0, 0.1, 0, 0.02);
            }
        }
    }

    /** Void/white particle wall for Domain Expansion Infinite Void. */
    public static void voidCurtain(ServerLevel world, Vec3 center, double radius, int count) {
        count = Math.min(count, cap());
        for (int i = 0; i < count; i++) {
            double angle = RANDOM.nextDouble() * 2 * Math.PI;
            double height = RANDOM.nextDouble() * 4;
            double x = center.x + radius * Math.cos(angle);
            double z = center.z + radius * Math.sin(angle);
            world.sendParticles(ParticleTypes.END_ROD, x, center.y + height, z, 1, 0, 0, 0, 0.01);
            world.sendParticles(ParticleTypes.WITCH, x, center.y + height, z, 1, 0, 0, 0, 0);
        }
    }
}
