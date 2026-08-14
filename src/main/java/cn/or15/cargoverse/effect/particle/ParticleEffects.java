package cn.or15.cargoverse.effect.particle;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Common call sites for local feedback and server-broadcast visual effects. */
public final class ParticleEffects {
    private ParticleEffects() {
    }

    public static void spawnLocal(Level level, SimpleParticleOptions particle, Vec3 position, Vec3 velocity) {
        if (level == null || !level.isClientSide) return;
        level.addParticle(particle, position.x, position.y, position.z, velocity.x, velocity.y, velocity.z);
    }

    public static void broadcast(ServerLevel level, SimpleParticleOptions particle, Vec3 position,
                                 int count, Vec3 spread, double speed) {
        if (level == null || count <= 0) return;
        level.sendParticles(particle, position.x, position.y, position.z, count,
            Math.abs(spread.x), Math.abs(spread.y), Math.abs(spread.z), Math.max(0.0D, speed));
    }
}
