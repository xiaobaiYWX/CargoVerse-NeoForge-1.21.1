package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.effect.particle.SimpleParticleOptions;
import com.simibubi.create.foundation.particle.ICustomParticleData;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Aeronautics-style particle type and provider registry. */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES =
        DeferredRegister.create(Registries.PARTICLE_TYPE, CargoVerseMod.MOD_ID);

    public static final Entry<SimpleParticleOptions> SIMPLE_EFFECT =
        register("simple_effect", SimpleParticleOptions::new);
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SPARKS_OUTBREAK =
        PARTICLE_TYPES.register("sparks_outbreak", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SPARKS_CONTINUED =
        PARTICLE_TYPES.register("sparks_continued", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> DIRECTIONAL_AIRFLOW =
        PARTICLE_TYPES.register("directional_airflow", () -> new SimpleParticleType(false));

    private ModParticles() {
    }

    private static <T extends ParticleOptions> Entry<T> register(String name,
                                                                 Supplier<? extends ICustomParticleData<T>> factory) {
        DeferredHolder<ParticleType<?>, ParticleType<T>> holder =
            PARTICLE_TYPES.register(name, () -> factory.get().createType());
        return new Entry<>(holder, factory);
    }

    public static void registerProviders(RegisterParticleProvidersEvent event) {
        SIMPLE_EFFECT.registerProvider(event);
    }

    public record Entry<T extends ParticleOptions>(DeferredHolder<ParticleType<?>, ParticleType<T>> holder,
                                                    Supplier<? extends ICustomParticleData<T>> factory) {
        public ParticleType<T> get() { return holder.get(); }
        private void registerProvider(RegisterParticleProvidersEvent event) {
            factory.get().register(get(), event);
        }
    }
}
