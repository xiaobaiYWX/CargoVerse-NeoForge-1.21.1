package cn.or15.cargoverse.client.effect.particle;

import cn.or15.cargoverse.effect.particle.SimpleParticleOptions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.util.Mth;

public final class SimpleEffectParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    private SimpleEffectParticle(ClientLevel level, double x, double y, double z,
                                 double vx, double vy, double vz,
                                 SimpleParticleOptions options, SpriteSet sprites) {
        super(level, x, y, z, vx, vy, vz);
        this.sprites = sprites;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.quadSize = options.scale();
        this.lifetime = options.lifetime();
        this.gravity = options.gravity();
        this.friction = 0.96F;
        this.hasPhysics = false;
        int color = options.color();
        setColor(((color >> 16) & 255) / 255.0F, ((color >> 8) & 255) / 255.0F, (color & 255) / 255.0F);
        setSpriteFromAge(sprites);
    }

    @Override public void tick() {
        super.tick();
        setSpriteFromAge(sprites);
        this.alpha = 1.0F - Mth.clamp((float) age / lifetime, 0.0F, 1.0F);
    }

    @Override public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static final class Factory implements ParticleProvider<SimpleParticleOptions> {
        private final SpriteSet sprites;
        public Factory(SpriteSet sprites) { this.sprites = sprites; }
        @Override public Particle createParticle(SimpleParticleOptions options, ClientLevel level,
                                                 double x, double y, double z,
                                                 double vx, double vy, double vz) {
            return new SimpleEffectParticle(level, x, y, z, vx, vy, vz, options, sprites);
        }
    }
}
