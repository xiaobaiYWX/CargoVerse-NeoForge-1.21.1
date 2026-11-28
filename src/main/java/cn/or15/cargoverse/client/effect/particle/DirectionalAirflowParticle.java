package cn.or15.cargoverse.client.effect.particle;

import cn.or15.cargoverse.registry.ModParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Four-frame downwash exported from the particle editor, with a flight-controlled duration. */
public final class DirectionalAirflowParticle extends TextureSheetParticle {
    private static final double RADIUS = 0.780196965664094;
    private static final double CONE_COS = Math.cos(Math.toRadians(10));
    private static final double SPEED = 0.199281341495874;
    private static final double SPEED_VARIATION = 0.240072394336208;
    private static final double RISE = 0.000224228520683784;
    private static final double DRAG = 0.843780063642418;
    private static final int FRAME_COUNT = 4;
    private final SpriteSet sprites;

    private DirectionalAirflowParticle(ClientLevel level, double x, double y, double z,
                                       double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        lifetime = 16;
        hasPhysics = false;
        setParticleSpeed(vx, vy, vz);
        updateAppearance();
    }

    /** Emits from a disk perpendicular to the drone's local down axis. */
    public static void emit(Level level, Vec3 center, Vec3 down) {
        var random = level.getRandom();
        var reference = Math.abs(down.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        var across = down.cross(reference).normalize();
        var around = down.cross(across);
        double angle = random.nextDouble() * Math.TAU;
        double radius = Math.sqrt(random.nextDouble()) * RADIUS;
        var origin = center.add(across.scale(Math.cos(angle) * radius)).add(around.scale(Math.sin(angle) * radius));

        double axial = Mth.lerp(random.nextDouble(), CONE_COS, 1);
        double radial = Math.sqrt(1 - axial * axial);
        double azimuth = random.nextDouble() * Math.TAU;
        double speed = SPEED * (1 + (random.nextDouble() * 2 - 1) * SPEED_VARIATION);
        var velocity = down.scale(axial).add(across.scale(Math.cos(azimuth) * radial))
            .add(around.scale(Math.sin(azimuth) * radial)).scale(speed);
        level.addParticle(ModParticles.DIRECTIONAL_AIRFLOW.get(), origin.x, origin.y, origin.z,
            velocity.x, velocity.y, velocity.z);
    }

    @Override public void tick() {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (++age >= lifetime) {
            remove();
            return;
        }
        yd += RISE;
        move(xd, yd, zd);
        xd *= DRAG;
        yd *= DRAG;
        zd *= DRAG;
        updateAppearance();
    }

    private void updateAppearance() {
        float progress = (float) age / lifetime;
        quadSize = curve(progress, 0.41306202F, 0.39445835F, 0.36908975F) / 2;
        alpha = curve(progress, 0.9F, 0.7F, 0.43425956F);
        roll = age * (-0.28269074F * Mth.DEG_TO_RAD);
        float gray = Mth.lerp(progress, 1F, 120F / 255F);
        setColor(gray, gray, gray);
        setSprite(sprites.get((int) (progress * FRAME_COUNT), FRAME_COUNT - 1));
    }

    private static float curve(float progress, float start, float middle, float end) {
        return progress < 0.5F ? Mth.lerp(progress * 2, start, middle)
            : Mth.lerp(progress * 2 - 1, middle, end);
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override public int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double vx, double vy, double vz) {
            // A zero-speed particle command previews the authored downward motion.
            if (vx == 0 && vy == 0 && vz == 0) vy = -SPEED;
            return new DirectionalAirflowParticle(level, x, y, z, vx, vy, vz, sprites);
        }
    }
}
