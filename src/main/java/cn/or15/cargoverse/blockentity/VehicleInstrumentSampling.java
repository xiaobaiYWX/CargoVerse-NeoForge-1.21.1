package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.mixin.sable.FloatingBlockControllerAccessor;
import cn.or15.cargoverse.mixin.sable.FloatingBlockDataAccessor;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentMotion;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.ServerBalloon;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.map.BalloonMap;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.physics.floating_block.FloatingClusterContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Server-thread-only, instrument-host cache. Components still receive their own ordinary numeric inputs. */
final class VehicleInstrumentSampling {
    static final int MOTION_INTERVAL = 4;
    static final int INFORMATION_INTERVAL = 20;
    // Values contain no vehicle/level references, so the weak keys cannot retain a world or removed body.
    private static final Map<ServerSubLevel, Samples> BODIES = new WeakHashMap<>();
    private static final LoadReading NO_LOAD = new LoadReading(Double.NaN, Double.NaN);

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

    static LoadReading load(ServerSubLevel vehicle, long now) {
        if (vehicle == null || vehicle.isRemoved()) return NO_LOAD;
        var samples = BODIES.computeIfAbsent(vehicle, ignored -> new Samples());
        long window = window(vehicle, now, INFORMATION_INTERVAL);
        if (samples.loadWindow != window) {
            var tracker = vehicle.getMassTracker();
            double mass = tracker != null && !tracker.isInvalid() && Double.isFinite(tracker.getMass())
                ? Math.rint(tracker.getMass()) : Double.NaN;
            double lift = maximumLift(vehicle);
            samples.load = new LoadReading(mass, Double.isFinite(lift) ? Math.rint(lift) : Double.NaN);
            samples.loadWindow = window;
        }
        return samples.load;
    }

    private static Vec3 readVelocity(ServerSubLevel vehicle) {
        var handle = RigidBodyHandle.of(vehicle);
        var velocity = handle != null && handle.isValid()
            ? handle.getLinearVelocity(new Vector3d()) : vehicle.latestLinearVelocity;
        return velocity != null && velocity.isFinite()
            ? new Vec3(velocity.x(), velocity.y(), velocity.z()) : VehicleInstrumentMotion.UNAVAILABLE;
    }

    /** Current-environment static capacity; excludes inertia limits, wings and actual applied forces. */
    private static double maximumLift(ServerSubLevel vehicle) {
        double gravity = DimensionPhysicsData.getGravity(vehicle.getLevel(), vehicle.logicalPose().position()).length();
        if (!Double.isFinite(gravity)) return Double.NaN;
        if (gravity == 0) return 0;
        var materials = ((FloatingBlockControllerAccessor) vehicle.getFloatingBlockController()).cargoverse$getFloatingMaterials();
        double lift = materialCapacity(materials) * gravity;
        for (var contraption : vehicle.getPlot().getContraptions()) {
            if (contraption.sable$isValid()) {
                lift += materialCapacity(contraption.sable$getFloatingClusterContainer()) * gravity;
            }
        }
        // Use unique balloon records, including remaining gas after the last heater is removed.
        for (var candidate : BalloonMap.MAP.get(vehicle.getLevel()).getBalloons()) {
            if (!(candidate instanceof ServerBalloon balloon) || !balloon.isValid()
                    || balloon.getCapacity() <= 0 || balloon.getTotalFilledVolume() <= 0
                    || Sable.HELPER.getContaining(vehicle.getLevel(), balloon.getControllerPos()) != vehicle) continue;
            Vec3 center = balloon.getCenter();
            Vector3d worldCenter = vehicle.logicalPose().transformPosition(new Vector3d(center.x, center.y, center.z));
            double pressure = DimensionPhysicsData.getAirPressure(vehicle.getLevel(), worldCenter);
            double balloonGravity = DimensionPhysicsData.getGravity(vehicle.getLevel(), worldCenter).length();
            lift += Math.max(0, balloon.getTotalLift()) * Math.max(0, pressure) * balloonGravity;
        }
        return lift;
    }

    private static double materialCapacity(FloatingClusterContainer container) {
        double capacity = 0;
        for (var cluster : container.clusters) {
            var material = cluster.getMaterial();
            if (material.liftStrength() <= 0) continue;
            var data = cluster.getBlockData();
            double amount = ((FloatingBlockDataAccessor) data).cargoverse$getMaterialAmount();
            double pressure = material.scaleWithPressure() ? data.getPressureScale() : 1.0D;
            capacity += material.liftStrength() * Math.max(0, amount) * Math.max(0, pressure);
        }
        return capacity;
    }

    record LoadReading(double mass, double lift) {}

    private static final class Samples {
        private long velocityWindow = Long.MIN_VALUE;
        private long loadWindow = Long.MIN_VALUE;
        private Vec3 velocity = VehicleInstrumentMotion.UNAVAILABLE;
        private LoadReading load = NO_LOAD;
    }
}
