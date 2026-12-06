package cn.or15.cargoverse.effect.particle;

import cn.or15.cargoverse.client.effect.particle.SimpleEffectParticle;
import cn.or15.cargoverse.registry.ModParticles;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.foundation.particle.ICustomParticleDataWithSprite;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Parameters for CargoVerse's reusable translucent particle. RGB is packed as 0xRRGGBB. */
public record SimpleParticleOptions(int color, float scale, int lifetime, float gravity)
    implements ParticleOptions, ICustomParticleDataWithSprite<SimpleParticleOptions> {
    private static final MapCodec<SimpleParticleOptions> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Codec.INT.fieldOf("color").forGetter(SimpleParticleOptions::color),
        Codec.FLOAT.fieldOf("scale").forGetter(SimpleParticleOptions::scale),
        Codec.INT.fieldOf("lifetime").forGetter(SimpleParticleOptions::lifetime),
        Codec.FLOAT.fieldOf("gravity").forGetter(SimpleParticleOptions::gravity)
    ).apply(instance, SimpleParticleOptions::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, SimpleParticleOptions> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.INT, SimpleParticleOptions::color,
        ByteBufCodecs.FLOAT, SimpleParticleOptions::scale,
        ByteBufCodecs.VAR_INT, SimpleParticleOptions::lifetime,
        ByteBufCodecs.FLOAT, SimpleParticleOptions::gravity,
        SimpleParticleOptions::new);

    public SimpleParticleOptions {
        color &= 0xFFFFFF;
        if (!(scale > 0.0F) || !Float.isFinite(scale)) throw new IllegalArgumentException("scale must be positive");
        if (lifetime <= 0) throw new IllegalArgumentException("lifetime must be positive");
        if (!Float.isFinite(gravity)) throw new IllegalArgumentException("gravity must be finite");
    }

    public SimpleParticleOptions() {
        this(0xFFFFFF, 0.10F, 16, 0.0F);
    }

    public static SimpleParticleOptions spark(int color) {
        return new SimpleParticleOptions(color, 0.10F, 16, 0.0F);
    }

    @Override public ParticleType<?> getType() { return ModParticles.SIMPLE_EFFECT.get(); }
    @Override public ParticleEngine.SpriteParticleRegistration<SimpleParticleOptions> getMetaFactory() {
        return SimpleEffectParticle.Factory::new;
    }
    @Override public MapCodec<SimpleParticleOptions> getCodec(ParticleType<SimpleParticleOptions> type) { return CODEC; }
    @Override public StreamCodec<? super RegistryFriendlyByteBuf, SimpleParticleOptions> getStreamCodec() { return STREAM_CODEC; }
}
