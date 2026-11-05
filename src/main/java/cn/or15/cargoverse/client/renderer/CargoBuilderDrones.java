package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.CargoBuilderBlock;
import cn.or15.cargoverse.blockentity.CargoBuilderBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;

import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

import java.util.Map;
import java.util.WeakHashMap;

/** Two visual drones share the folded model, with independently animated hinges and rotors. */
final class CargoBuilderDrones {
    private static final PartialModel BODY = part("body"),
            TOOL = part("tool"),
            RIGHT = part("right_arm"),
            LEFT = part("left_arm"),
            RIGHT_ROTOR = part("right_rotor"),
            LEFT_ROTOR = part("left_rotor");
    private final Map<CargoBuilderBlockEntity, Flight> flights = new WeakHashMap<>();
    private static long particleTick = Long.MIN_VALUE;
    private static int particleCount;

    private static final class Flight {
        long job, particles = Long.MIN_VALUE;
        double changed;
        double frame = Double.NaN;
        double workTime;
        final boolean[] welding = new boolean[2];
        final double[] workHeight = new double[2];
        final Vec3[] positions = new Vec3[2], departures = new Vec3[2];
        final double[] yaw = new double[2];
        final double[] spin = new double[2];
        final CargoBuilderDroneSound[] sound = new CargoBuilderDroneSound[2];
        final long[] nextWeldSound = new long[2];
        boolean returning;
    }

    private static PartialModel part(String name) {
        return ModPartialModels.block("cargo_builder/drone/" + name);
    }

    static void init() {
        /* Load partials during client bootstrap, before model baking. */
    }

    void render(
            CargoBuilderBlockEntity be, float partial, PoseStack poses, MultiBufferSource buffers) {
        if (!(be.getLevel() instanceof ClientLevel level)) return;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (camera.distanceToSqr(be.getBlockPos().getCenter()) > 64 * 64) return;
        double now = level.getGameTime() + partial;
        var f = flights.computeIfAbsent(be, ignored -> new Flight());
        double delta = Double.isFinite(f.frame) ? Math.max(0, Math.min(2, now - f.frame)) : 0;
        f.frame = now;
        var facing = be.getBlockState().getValue(CargoBuilderBlock.FACING);
        boolean active = be.busy() && !be.preview.isEmpty();
        long job = active ? be.visualJobId() : 0;
        if (job != f.job) {
            f.job = job;
            f.changed = now;
            f.returning = !active;
            f.workTime = 0;
            java.util.Arrays.fill(f.welding, false);
            for (int i = 0; i < 2; i++)
                f.departures[i] =
                        f.positions[i] == null
                                ? CargoBuilderDroneMotion.dock(facing, i)
                                : f.positions[i];
        }
        double elapsed = Math.max(0, now - f.changed);
        boolean printing = be.printing();
        if (printing) f.workTime += delta;
        double progress =
                be.duration > 0
                        ? Math.min(1, (be.progress + (printing ? partial : 0)) / be.duration)
                        : 0;
        Vec3 origin = Vec3.atLowerCornerOf(be.outputOrigin.subtract(be.getBlockPos()));
        boolean emit =
                printing
                        && elapsed >= 40
                        && f.particles != level.getGameTime()
                        && level.getGameTime() % 6 == Math.floorMod(be.getBlockPos().asLong(), 6)
                        && camera.distanceToSqr(be.getBlockPos().getCenter()) < 32 * 32
                        && !Minecraft.getInstance().isPaused();
        if (emit) f.particles = level.getGameTime();
        for (int i = 0; i < 2; i++) {
            var cycle = CargoBuilderDroneMotion.workCycle(Math.max(0, f.workTime - 40), i);
            if (cycle.welding() && !f.welding[i]) f.workHeight[i] = progress;
            f.welding[i] = cycle.welding();
            double workProgress = cycle.welding() ? f.workHeight[i] : progress;
            Vec3 dock = CargoBuilderDroneMotion.dock(facing, i), at = dock, target = null;
            double unfold = 0, rotor = 0, toolDeploy = 0;
            if (active) {
                double phase = cycle.phase();
                Vec3 orbit =
                        CargoBuilderDroneMotion.orbit(
                                origin,
                                be.preview.sizeX(),
                                be.preview.sizeY(),
                                be.preview.sizeZ(),
                                workProgress,
                                phase);
                if (printing || f.positions[i] == null || elapsed < 40) {
                    at =
                            elapsed < 12
                                    ? dock
                                    : CargoBuilderDroneMotion.travel(
                                            f.departures[i], orbit, (elapsed - 12) / 28);
                } else at = f.positions[i];
                unfold = CargoBuilderDroneMotion.smooth(elapsed / 12);
                rotor = unfold;
                // The welding arm extends below the body: deploy only after leaving the pad.
                toolDeploy = CargoBuilderDroneMotion.smooth((elapsed - 20) / 16);
                target =
                        CargoBuilderDroneMotion.workPoint(
                                origin,
                                be.preview.sizeX(),
                                be.preview.sizeY(),
                                be.preview.sizeZ(),
                                workProgress,
                                at);
                if (elapsed > 12)
                    f.yaw[i] = Math.toDegrees(Math.atan2(target.x - at.x, target.z - at.z));
            } else if (f.returning && elapsed < 40) {
                at = CargoBuilderDroneMotion.travel(f.departures[i], dock, elapsed / 28);
                unfold = 1 - CargoBuilderDroneMotion.smooth((elapsed - 28) / 12);
                rotor = unfold;
                toolDeploy = 1 - CargoBuilderDroneMotion.smooth(elapsed / 14);
            } else {
                f.yaw[i] = facing.toYRot();
            }
            f.positions[i] = at;
            f.spin[i] = (f.spin[i] + delta * 48 * rotor) % 360;
            Vec3 world = at.add(Vec3.atLowerCornerOf(be.getBlockPos()));
            updateSound(be, f, i, world, rotor);
            if (printing
                    && elapsed >= 40
                    && cycle.welding()
                    && target != null
                    && !Minecraft.getInstance().isPaused()
                    && camera.distanceToSqr(world) < 24 * 24
                    && level.getGameTime() >= f.nextWeldSound[i]) {
                Vec3 weld = target.add(Vec3.atLowerCornerOf(be.getBlockPos()));
                level.playLocalSound(
                        weld.x,
                        weld.y,
                        weld.z,
                        SoundEvents.FIRE_EXTINGUISH,
                        SoundSource.BLOCKS,
                        0.25F,
                        1.15F + i * 0.08F,
                        false);
                f.nextWeldSound[i] = level.getGameTime() + 12;
            }
            int light =
                    level.hasChunkAt(BlockPos.containing(world))
                            ? LevelRenderer.getLightColor(level, BlockPos.containing(world))
                            : LightTexture.FULL_BRIGHT;
            poses.pushPose();
            poses.translate(at.x, at.y, at.z);
            poses.mulPose(Axis.YP.rotationDegrees((float) f.yaw[i]));
            poses.translate(-8.5 / 16, 0, -8.5 / 16);
            draw(BODY, be.getBlockState(), poses, buffers, light);
            hinge(
                    RIGHT,
                    RIGHT_ROTOR,
                    11,
                    13,
                    90 * unfold,
                    f.spin[i],
                    be.getBlockState(),
                    poses,
                    buffers,
                    light);
            hinge(
                    LEFT,
                    LEFT_ROTOR,
                    6,
                    4,
                    -90 * unfold,
                    -f.spin[i],
                    be.getBlockState(),
                    poses,
                    buffers,
                    light);
            poses.pushPose();
            pivot(poses, 8.5, 1, 11);
            poses.mulPose(Axis.XP.rotationDegrees((float) (135 * toolDeploy)));
            pivot(poses, -8.5, -1, -11);
            draw(TOOL, be.getBlockState(), poses, buffers, light);
            poses.popPose();
            poses.popPose();
            if (emit && cycle.welding() && target != null)
                sparks(level, be, world, target, f.yaw[i]);
        }
    }

    private static void updateSound(
            CargoBuilderBlockEntity be, Flight flight, int drone, Vec3 at, double rotor) {
        var sound = flight.sound[drone];
        if (rotor <= 0.03
                || Minecraft.getInstance()
                                .gameRenderer
                                .getMainCamera()
                                .getPosition()
                                .distanceToSqr(at)
                        > 32 * 32) {
            if (sound != null) sound.finish();
            flight.sound[drone] = null;
        } else if (sound == null || sound.isStopped()) {
            sound = new CargoBuilderDroneSound(be, at, (float) rotor, drone);
            flight.sound[drone] = sound;
            Minecraft.getInstance().getSoundManager().play(sound);
        } else sound.update(at, (float) rotor);
    }

    AABB bounds(CargoBuilderBlockEntity be) {
        AABB bounds = new AABB(be.getBlockPos()).inflate(2);
        var f = flights.get(be);
        if (f != null)
            for (var at : f.positions)
                if (at != null)
                    bounds =
                            bounds.minmax(
                                    new AABB(
                                                    at.add(Vec3.atLowerCornerOf(be.getBlockPos())),
                                                    at.add(Vec3.atLowerCornerOf(be.getBlockPos())))
                                            .inflate(1.5));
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
        p.mulPose(Axis.XP.rotationDegrees((float) (spin % 360)));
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

    private static void sparks(
            ClientLevel level,
            CargoBuilderBlockEntity be,
            Vec3 drone,
            Vec3 localTarget,
            double yaw) {
        if (particleTick != level.getGameTime()) {
            particleTick = level.getGameTime();
            particleCount = 0;
        }
        if (particleCount + 4 > 24) return;
        particleCount += 4;
        Vec3 target = localTarget.add(Vec3.atLowerCornerOf(be.getBlockPos()));
        double r = Math.toRadians(yaw);
        Vec3 tool = drone.add(Math.sin(r) * 0.47, -0.25, Math.cos(r) * 0.47);
        for (int j = 1; j <= 3; j++) {
            Vec3 at = tool.lerp(target, j / 4.0),
                    velocity = target.subtract(tool).normalize().scale(0.08);
            level.addParticle(
                    ParticleTypes.END_ROD, at.x, at.y, at.z, velocity.x, velocity.y, velocity.z);
        }
        level.addParticle(ParticleTypes.ELECTRIC_SPARK, target.x, target.y, target.z, 0, 0.03, 0);
    }
}
