package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentMotion;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Server-thread-only, instrument-host cache. Components still receive their own ordinary numeric inputs. */
final class VehicleInstrumentSampling {
    static final int MOTION_INTERVAL = 4;
    // Values contain no vehicle/level references, so the weak keys cannot retain a world or removed body.
    private static final Map<ServerSubLevel, Samples> BODIES = new WeakHashMap<>();

    private VehicleInstrumentSampling() {}

    static int phase(ServerSubLevel vehicle, BlockPos pos, int interval) {
        int hash = vehicle == null ? pos.hashCode() : vehicle.getUniqueId().hashCode();
        return Math.floorMod(hash, interval);
    }

    static long nextTick(long now, int phase, int interval) {
        return now + 1 + Math.floorMod(phase - Math.floorMod(now + 1, interval), interval);
    }

    private static long window(ServerSubLevel vehicle, long now, int interval) {
        return Math.floorDiv(now - phase(vehicle, BlockPos.ZERO, interval), interval);
    }

    static Vec3 velocity(ServerSubLevel vehicle, long now) {
        if (vehicle == null || vehicle.isRemoved()) return VehicleInstrumentMotion.UNAVAILABLE;
        var samples = BODIES.computeIfAbsent(vehicle, ignored -> new Samples());
        long window = window(vehicle, now, MOTION_INTERVAL);
        if (samples.velocityWindow != window) {
            samples.velocity = readVelocity(vehicle);
            samples.velocityWindow = window;
        }
        return samples.velocity;
    }

    private static Vec3 readVelocity(ServerSubLevel vehicle) {
        var handle = RigidBodyHandle.of(vehicle);
        var velocity = handle != null && handle.isValid()
            ? handle.getLinearVelocity(new Vector3d()) : vehicle.latestLinearVelocity;
        return velocity != null && velocity.isFinite()
            ? new Vec3(velocity.x(), velocity.y(), velocity.z()) : VehicleInstrumentMotion.UNAVAILABLE;
    }

    private static final class Samples {
        private long velocityWindow = Long.MIN_VALUE;
        private Vec3 velocity = VehicleInstrumentMotion.UNAVAILABLE;
    }
}
