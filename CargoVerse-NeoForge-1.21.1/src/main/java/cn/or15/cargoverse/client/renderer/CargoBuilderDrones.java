package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.CargoBuilderBlock;
import cn.or15.cargoverse.blockentity.CargoBuilderBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.ponder.CargoBuilderPonderPlayback;
import cn.or15.cargoverse.registry.ModParticles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;

import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

import static cn.or15.cargoverse.client.renderer.CargoBuilderDroneMotion.MODEL_CENTER;
import static cn.or15.cargoverse.client.renderer.CargoBuilderDroneMotion.WELDER_PIVOT;

/** Two visual drones share the folded model, with independently animated hinges and rotors. */
final class CargoBuilderDrones {
    private static final PartialModel BODY = part("body"),
            TOOL = part("tool"),
            RIGHT = part("right_arm"),
            LEFT = part("left_arm"),
            RIGHT_ROTOR = part("right_rotor"),
            LEFT_ROTOR = part("left_rotor");
    private final Map<CargoBuilderBlockEntity, Flight> flights = new WeakHashMap<>();
    private static final int MAX_SPARKS_PER_TICK = 24;
    static final double TAKEOFF_END = 40;

    private static final class Flight {
        long job;
        double changed;
        double frame = Double.NaN;
        double workTime;
        CargoBuilderDroneMotion.Track track;
        CargoBuilderDroneMotion.WorkRoute route;
        final Drone[] drones = {new Drone(), new Drone()};
    }

    private static final class Drone {
        final DroneFlightEffects effects = new DroneFlightEffects();
        CargoBuilderDroneMotion.Landing landing;
        Vec3 position;
        Vec3 departure;
        Vec3 weldNozzle;
        float yaw;
        float departureYaw;
        double spin;
        float rotorStrength;
        int sparkRemainder;
        long nextWeldSoundTick;
    }

    private static PartialModel part(String name) {
        return ModPartialModels.block("cargo_builder/drone/" + name);
    }

    static void init() {
        /* Load partials during client bootstrap, before model baking. */
    }

    void render(
            CargoBuilderBlockEntity be, float partial, PoseStack poses, MultiBufferSource buffers,
            CargoBuilderPonderPlayback ponder) {
        if (ponder != null) {
            var flight = ponder.flight();
            double elapsed = ponder.buildElapsed(partial);
            int light = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above(2));
            for (int i = 0; i < 2; i++) {
                var drone = flight.sample(elapsed, i);
                drawDrone(be.getBlockState(), poses, buffers, light, drone.position(), drone.yaw(), drone.unfold(),
                    Math.max(elapsed, 0) * 48 * drone.unfold(), drone.toolPitch());
            }
            return;
        }
        if (!(be.getLevel() instanceof ClientLevel level)) return;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (camera.distanceToSqr(be.getBlockPos().getCenter()) > 64 * 64) return;
        double now = DroneRenderTime.atFrame(level.getGameTime(), partial);
        var f = flights.computeIfAbsent(be, ignored -> new Flight());
        double delta = Double.isFinite(f.frame) ? Math.clamp(now - f.frame, 0, 2) : 0;
        f.frame = now;
        var facing = be.getBlockState().getValue(CargoBuilderBlock.FACING);
        boolean active = be.busy() && !be.preview.isEmpty();
        long job = active ? be.visualJobId() : 0;
        if (job != f.job) {
            f.job = job;
            f.changed = now;
            f.workTime = 0;
            if (active) {
                var origin = Vec3.atLowerCornerOf(be.outputOrigin.subtract(be.getBlockPos()));
                f.track = new CargoBuilderDroneMotion.Track(
                    origin, be.preview.sizeX(), be.preview.sizeY(), be.preview.sizeZ());
                f.route = new CargoBuilderDroneMotion.WorkRoute(f.track, facing, job ^ be.getBlockPos().asLong());
            } else {
                f.route = null;
            }
            for (int i = 0; i < f.drones.length; i++) {
                var drone = f.drones[i];
                var dock = CargoBuilderDroneMotion.dock(facing, i);
                drone.departure = drone.position == null ? dock : drone.position;
                drone.departureYaw = drone.position == null ? facing.toYRot() : drone.yaw;
                drone.sparkRemainder = 0;
                drone.landing = active ? null : f.track.landing(drone.departure, dock);
            }
        }
        double elapsed = Math.max(0, now - f.changed);
        boolean printing = be.printing();
        if (active && printing && elapsed > TAKEOFF_END) f.workTime += Math.min(delta, elapsed - TAKEOFF_END);
        Vec3 base = Vec3.atLowerCornerOf(be.getBlockPos());
        // A fixed light sample prevents flashes as a drone crosses block or chunk boundaries.
        int light = LevelRenderer.getLightColor(level, be.getBlockPos().above(2));
        for (int i = 0; i < f.drones.length; i++) {
            var drone = f.drones[i];
            Vec3 at;
            boolean welding = false;
            double unfold = 0, toolDeploy = 0;
            if (active) {
                if (elapsed < TAKEOFF_END) {
                    var first = f.route.firstPosition(i);
                    double takeoff = (elapsed - 12) / (TAKEOFF_END - 12);
                    at = CargoBuilderDroneMotion.travel(drone.departure, first, takeoff);
                    float workYaw = lookAt(first, f.track.weldPoint(first));
                    drone.yaw = Mth.rotLerp((float) CargoBuilderDroneMotion.smooth(takeoff), drone.departureYaw, workYaw);
                } else {
                    var work = f.route.sample(f.workTime, i);
                    at = work.position();
                    drone.yaw = lookAt(at, f.track.weldPoint(at));
                    welding = printing && work.welding();
                }
                unfold = CargoBuilderDroneMotion.smooth(elapsed / 12);
                // The welding arm extends below the body: deploy only after leaving the pad.
                toolDeploy = CargoBuilderDroneMotion.smooth((elapsed - 20) / 16);
            } else if (drone.landing != null && elapsed < drone.landing.duration() + 12) {
                var landing = drone.landing;
                at = landing.position(elapsed);
                unfold = 1 - CargoBuilderDroneMotion.smooth((elapsed - landing.duration()) / 12);
                toolDeploy = 1 - CargoBuilderDroneMotion.smooth(elapsed / 14);
                drone.yaw = Mth.rotLerp((float) CargoBuilderDroneMotion.smooth(elapsed / landing.duration()),
                    drone.departureYaw, facing.toYRot());
            } else {
                drone.landing = null;
                at = CargoBuilderDroneMotion.dock(facing, i);
                drone.yaw = facing.toYRot();
            }
            drone.position = at;
            drone.spin = (drone.spin + delta * 48 * unfold) % 360;
            drone.rotorStrength = (float) unfold;
            float toolPitch = (float) (135 * toolDeploy);
            drone.weldNozzle = welding
                ? CargoBuilderDroneMotion.weldingNozzle(at.add(base), drone.yaw, toolPitch) : null;
            drawDrone(be.getBlockState(), poses, buffers, light, at, drone.yaw, unfold, drone.spin, toolPitch);
        }
    }

    private static void drawDrone(
            BlockState state, PoseStack poses, MultiBufferSource buffers, int light,
            Vec3 at, float yaw, double unfold, double spin, float toolPitch) {
        poses.pushPose();
        poses.translate(at.x, at.y, at.z);
        poses.mulPose(Axis.YP.rotationDegrees(yaw));
        poses.translate(-MODEL_CENTER / 16, 0, -MODEL_CENTER / 16);
        draw(BODY, state, poses, buffers, light);
        hinge(RIGHT, RIGHT_ROTOR, 11, 13, 90 * unfold, spin, state, poses, buffers, light);
        hinge(LEFT, LEFT_ROTOR, 6, 4, -90 * unfold, -spin, state, poses, buffers, light);
        poses.pushPose();
        pivot(poses, WELDER_PIVOT.x, WELDER_PIVOT.y, WELDER_PIVOT.z);
        poses.mulPose(Axis.XP.rotationDegrees(toolPitch));
        pivot(poses, -WELDER_PIVOT.x, -WELDER_PIVOT.y, -WELDER_PIVOT.z);
        draw(TOOL, state, poses, buffers, light);
        poses.popPose();
        poses.popPose();
    }

    static float lookAt(Vec3 from, Vec3 target) {
        return (float) Math.toDegrees(Math.atan2(target.x - from.x, target.z - from.z));
    }

    AABB bounds(CargoBuilderBlockEntity be) {
        AABB bounds = new AABB(be.getBlockPos()).inflate(2);
        var f = flights.get(be);
        if (f == null) return bounds;
        var base = Vec3.atLowerCornerOf(be.getBlockPos());
        for (var drone : f.drones) {
            if (drone.position != null) {
                var point = drone.position.add(base);
                bounds = bounds.minmax(new AABB(point, point).inflate(1.5));
            }
        }
        return bounds;
    }

    private static void hinge(
            PartialModel arm,
            PartialModel rotor,
            double x,
            double rotorX,
            double fold,
            double spin,
            BlockState state,
            PoseStack p,
            MultiBufferSource b,
            int light) {
        p.pushPose();
        pivot(p, x, 7, 8);
        p.mulPose(Axis.ZP.rotationDegrees((float) fold));
        pivot(p, -x, -7, -8);
        draw(arm, state, p, b, light);
        pivot(p, rotorX, 3.5, 8.5);
        p.mulPose(Axis.XP.rotationDegrees((float) spin));
        pivot(p, -rotorX, -3.5, -8.5);
        draw(rotor, state, p, b, light);
        p.popPose();
    }

    private static void pivot(PoseStack p, double x, double y, double z) {
        p.translate(x / 16, y / 16, z / 16);
    }

    private static void draw(
            PartialModel model, BlockState state, PoseStack p, MultiBufferSource b, int light) {
        CachedBuffers.partial(model, state)
                .light(light)
                .renderInto(p, b.getBuffer(RenderType.cutout()));
    }

    void tickEffects(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        if (minecraft.isPaused() && level != null) return;
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        int remaining = MAX_SPARKS_PER_TICK;
        var entries = flights.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            var builder = entry.getKey();
            var flight = entry.getValue();
            if (level == null || builder.getLevel() != level || builder.isRemoved()) {
                for (var drone : flight.drones) drone.effects.stop(minecraft);
                entries.remove();
                continue;
            }
            boolean currentFrame = level.getGameTime() - flight.frame <= 4;
            boolean printing = currentFrame && builder.printing() && flight.job == builder.visualJobId();
            Vec3 base = Vec3.atLowerCornerOf(builder.getBlockPos());
            for (int i = 0; i < flight.drones.length; i++) {
                var drone = flight.drones[i];
                var position = currentFrame && drone.rotorStrength > 0 ? drone.position.add(base) : null;
                drone.effects.tick(minecraft, level, builder, position, 3.5 / 16, drone.rotorStrength, i);
                if (printing && drone.weldNozzle != null) {
                    remaining -= tickWelding(level, drone, camera, i, remaining);
                } else drone.sparkRemainder = 0;
            }
        }
    }

    private static int tickWelding(ClientLevel level, Drone drone, Vec3 camera, int index, int budget) {
        var nozzle = drone.weldNozzle;
        double distance = camera.distanceToSqr(nozzle);
        long tick = level.getGameTime();
        if (distance < 24 * 24 && tick >= drone.nextWeldSoundTick) {
            level.playLocalSound(nozzle.x, nozzle.y, nozzle.z, SoundEvents.FIRE_EXTINGUISH,
                SoundSource.BLOCKS, 0.25F, 1.15F + index * 0.08F, false);
            drone.nextWeldSoundTick = tick + 12;
        }
        if (budget == 0 || distance >= 32 * 32) return 0;

        // The exported 28 sparks per second are 7 every 5 ticks per welding drone.
        int pending = drone.sparkRemainder + 7;
        drone.sparkRemainder = pending % 5;
        int count = Math.min(pending / 5, budget);
        for (int spark = 0; spark < count; spark++) {
            level.addParticle(ModParticles.SPARKS_CONTINUED.get(), nozzle.x, nozzle.y, nozzle.z, 0, 0, 0);
        }
        return count;
    }
}
