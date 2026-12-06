package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.client.effect.particle.DirectionalAirflowParticle;
import cn.or15.cargoverse.registry.ModParticles;
import net.createmod.ponder.api.level.PonderLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static cn.or15.cargoverse.client.renderer.CargoBuilderDroneMotion.smooth;
import static cn.or15.cargoverse.client.renderer.CargoBuilderDrones.TAKEOFF_END;
import static cn.or15.cargoverse.client.renderer.CargoBuilderDrones.lookAt;

/** Runs the normal drone route on a seekable scene clock, including a landing after the build ends. */
public final class CargoBuilderPonderFlight {
    private final Vec3 base;
    private final Direction facing;
    private final int duration;
    private final long seed;
    private final CargoBuilderDroneMotion.Track track;
    private CargoBuilderDroneMotion.WorkRoute route;
    private double lastWorkTime;

    public CargoBuilderPonderFlight(BlockPos builder, Direction facing, BlockPos output, Vec3i size, int duration) {
        this.base = Vec3.atLowerCornerOf(builder);
        this.facing = facing;
        this.duration = duration;
        this.seed = builder.asLong();
        this.track = new CargoBuilderDroneMotion.Track(Vec3.atLowerCornerOf(output.subtract(builder)),
            size.getX(), size.getY(), size.getZ());
        this.route = new CargoBuilderDroneMotion.WorkRoute(track, facing, seed);
    }

    record Pose(Vec3 position, float yaw, double unfold, float toolPitch, boolean welding) {}

    Pose sample(double elapsed, int side) {
        var dock = CargoBuilderDroneMotion.dock(facing, side);
        float dockYaw = facing.toYRot();
        if (elapsed < 0 || elapsed >= duration + 68) return new Pose(dock, dockYaw, 0, 0, false);
        if (elapsed < TAKEOFF_END) {
            var first = route.firstPosition(side);
            double travel = (elapsed - 12) / (TAKEOFF_END - 12);
            float yaw = Mth.rotLerp((float) smooth(travel), dockYaw, lookAt(first, track.weldPoint(first)));
            return new Pose(CargoBuilderDroneMotion.travel(dock, first, travel), yaw,
                smooth(elapsed / 12), (float) (135 * smooth((elapsed - 20) / 16)), false);
        }

        double workTime = Math.min(elapsed, duration) - TAKEOFF_END;
        if (workTime < lastWorkTime) route = new CargoBuilderDroneMotion.WorkRoute(track, facing, seed);
        lastWorkTime = workTime;
        var work = route.sample(workTime, side);
        float yaw = lookAt(work.position(), track.weldPoint(work.position()));
        if (elapsed < duration) return new Pose(work.position(), yaw, 1, 135, work.welding());

        var landing = track.landing(work.position(), dock);
        double returning = elapsed - duration;
        return new Pose(landing.position(returning),
            Mth.rotLerp((float) smooth(returning / landing.duration()), yaw, dockYaw),
            1 - smooth((returning - landing.duration()) / 12),
            (float) (135 * (1 - smooth(returning / 14))), false);
    }

    public void emitEffects(PonderLevel level, int elapsed) {
        if (elapsed <= 0 || elapsed >= duration + 68) return;
        for (int side = 0; side < 2; side++) {
            var drone = sample(elapsed, side);
            var position = drone.position().add(base);
            if (drone.unfold() > .03 && elapsed * 8 / 20 != (elapsed - 1) * 8 / 20)
                DirectionalAirflowParticle.emit(level, position.add(0, 3.5 / 16, 0), new Vec3(0, -1, 0));
            if (drone.welding()) {
                var nozzle = CargoBuilderDroneMotion.weldingNozzle(position, drone.yaw(), drone.toolPitch());
                int count = elapsed * 7 / 5 - (elapsed - 1) * 7 / 5;
                for (int i = 0; i < count; i++)
                    level.addParticle(ModParticles.SPARKS_CONTINUED.get(), nozzle.x, nozzle.y, nozzle.z, 0, 0, 0);
            }
        }
    }
}
