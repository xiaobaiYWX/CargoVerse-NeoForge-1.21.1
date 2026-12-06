package cn.or15.cargoverse.client.effect.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Both exported effects use the same motion and life curves, with separate sprite sets. */
public final class WeldingSparkParticle extends TextureSheetParticle {
    private static final double MIN_CONE_COS = Math.cos(Math.toRadians(83));
    private static final double SPEED = 0.160590277777778;
    private static final double SPEED_VARIATION = 0.362847222222222;
    private static final double DRAG = 0.926041666666667;
    private final SpriteSet sprites;

    private WeldingSparkParticle(ClientLevel level, double x, double y, double z,
                                 Vec3 velocity, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.lifetime = 20;
        this.hasPhysics = false;
        setParticleSpeed(velocity.x, velocity.y, velocity.z);
        updateAppearance();
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (++age >= lifetime) {
            remove();
            return;
        }
        yd -= 0.03;
        move(xd, yd, zd);
        xd *= DRAG;
        yd *= DRAG;
        zd *= DRAG;
        roll = age * (20 * Mth.DEG_TO_RAD);
        updateAppearance();
    }

    private void updateAppearance() {
        float progress = (float) age / lifetime;
        quadSize = (progress < 0.5F
            ? Mth.lerp(progress * 2, 0.29015625F, 0.15265625F)
            : Mth.lerp(progress * 2 - 1, 0.15265625F, 0.13890625F)) / 2;
        setColor(Mth.lerp(progress, 253, 189) / 255,
            Mth.lerp(progress, 229, 85) / 255, Mth.lerp(progress, 73, 40) / 255);
        setSprite(sprites.get((int) (progress * 4), 3));
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override public int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }

    public record Provider(SpriteSet sprites, int particlesPerSpawn) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double vx, double vy, double vz) {
            var random = level.getRandom();
            var vector = new Vec3(vx, vy, vz);
            if (particlesPerSpawn == 1) {
                var velocity = vector.lengthSqr() == 0 ? scatter(random) : vector;
                return new WeldingSparkParticle(level, x, y, z, velocity, sprites);
            }
            // A direction from the connector defines its joint plane. The zero-vector command keeps the authored cone.
            var axis = vector.normalize();
            var reference = Math.abs(axis.y) < 0.9 ? Direction.UP : Direction.EAST;
            var across = axis.cross(Vec3.atLowerCornerOf(reference.getNormal())).normalize();
            var around = axis.cross(across);
            var center = new Vec3(x, y, z);
            double phase = random.nextDouble() * Math.TAU;
            Particle first = burstSpark(level, center, axis, across, around, phase, random);
            // The engine queues the returned spark. Queue the rest without invoking the provider again.
            var engine = Minecraft.getInstance().particleEngine;
            for (int i = 1; i < particlesPerSpawn; i++) {
                double angle = phase + Math.TAU * i / particlesPerSpawn;
                engine.add(burstSpark(level, center, axis, across, around, angle, random));
            }
            return first;
        }

        private Particle burstSpark(ClientLevel level, Vec3 center, Vec3 axis, Vec3 across, Vec3 around,
                                    double angle, RandomSource random) {
            if (axis.lengthSqr() == 0) {
                return new WeldingSparkParticle(level, center.x, center.y, center.z, scatter(random), sprites);
            }
            var outward = across.scale(Math.cos(angle)).add(around.scale(Math.sin(angle)));
            // Start just beyond the housing perimeter and back from the contact plane.
            var origin = center.add(outward.scale(0.54 + random.nextDouble() * 0.06))
                .add(axis.scale(-0.12 + random.nextDouble() * 0.08));
            var velocity = outward.scale(0.13 + random.nextDouble() * 0.13)
                .add(axis.scale((random.nextDouble() - 0.35) * 0.16));
            return new WeldingSparkParticle(level, origin.x, origin.y, origin.z, velocity, sprites);
        }

        private static Vec3 scatter(RandomSource random) {
            double cosine = Mth.lerp(random.nextDouble(), 1, MIN_CONE_COS);
            double azimuth = random.nextDouble() * Math.TAU;
            double speed = SPEED * (1 + (random.nextDouble() * 2 - 1) * SPEED_VARIATION);
            double radial = Math.sqrt(1 - cosine * cosine) * speed;
            return new Vec3(Math.cos(azimuth) * radial, cosine * speed, Math.sin(azimuth) * radial);
        }
    }
}
