package cn.or15.cargoverse.rail;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.CargoRailBlock;
import cn.or15.cargoverse.blockentity.CargoRailTrolleyBlockEntity;
import cn.or15.cargoverse.registry.ModParticles;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePrePhysicsTickEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static cn.or15.cargoverse.rail.StraightRailGeometry.*;

/** Small straight-cell attachment runtime. No legacy paths, node graphs, or mass overrides. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID)
public final class StraightRailTrolleys {
    public record Target(BlockPos pos, UUID bodyId, Direction.Axis axis, Direction facing) {}
    private static final Map<ServerLevel, State> LEVELS = new IdentityHashMap<>();
    private static final int CAPTURE_INTERVAL_TICKS = 5;
    private static final int ALIGNMENT_TICKS = 8;
    private static final int SPARK_INTERVAL_TICKS = 2;
    private static final double MIN_SPARK_TRAVEL = 0.005;
    private static final double AXIAL_VELOCITY_RETAINED_PER_TICK = .85;
    private static final double AXIAL_STOP_SPEED = .05;
    private static final EnumSet<ConstraintJointAxis> LOCKS = EnumSet.of(
        ConstraintJointAxis.LINEAR_Y, ConstraintJointAxis.LINEAR_Z,
        ConstraintJointAxis.ANGULAR_X, ConstraintJointAxis.ANGULAR_Y, ConstraintJointAxis.ANGULAR_Z);
    private StraightRailTrolleys() {}

    public static void register(ServerLevel level, CargoRailTrolleyBlockEntity trolley) {
        LEVELS.computeIfAbsent(level, ignored -> new State()).trolleys.add(trolley);
    }
    public static void unregister(ServerLevel level, CargoRailTrolleyBlockEntity trolley) {
        State state = LEVELS.get(level);
        if (state == null) return;
        state.trolleys.remove(trolley);
        Connection connection = state.connections.get(trolley);
        if (connection != null) release(state, connection, false);
        if (state.trolleys.isEmpty() && state.connections.isEmpty()) LEVELS.remove(level);
    }

    @SubscribeEvent public static void beforePhysics(ForgeSablePrePhysicsTickEvent event) {
        ServerLevel level = event.getPhysicsSystem().getLevel();
        State state = LEVELS.get(level);
        if (state == null) return;
        long tick = level.getGameTime();
        boolean newTick = state.lastTick != tick;
        state.lastTick = tick;
        for (CargoRailTrolleyBlockEntity trolley : List.copyOf(state.trolleys)) {
            if (trolley.isRemoved()) { unregister(level, trolley); continue; }
            Connection connection = state.connections.get(trolley);
            if (connection != null) {
                if (newTick) update(level, state, connection);
                dampSliding(level, connection, event.getTimeStep());
                continue;
            }
            if (!newTick || Math.floorMod(tick + trolley.getBlockPos().asLong(), CAPTURE_INTERVAL_TICKS) != 0) continue;
            if (!(owner(level, trolley.getBlockPos()) instanceof ServerSubLevel cargo) || !live(cargo)) continue;
            if (state.byCargo.containsKey(cargo.getUniqueId())) continue;
            Hit hit = restored(level, trolley, cargo);
            if (hit == null && trolley.savedTarget() == null) hit = nearest(level, trolley, cargo);
            if (hit == null) continue;
            Connection captured = new Connection(trolley, cargo, hit);
            state.connections.put(trolley, captured);
            state.byCargo.put(cargo.getUniqueId(), captured);
            update(level, state, captured);
        }
    }

    /** Dampen only motion relative to the rail along its world-space axis, once per physics step. */
    private static void dampSliding(ServerLevel level, Connection connection, double timeStep) {
        if (!Boolean.TRUE.equals(connection.sliding) || connection.handle == null || !connection.handle.isValid()
            || connection.cargo.isRemoved() || connection.main != null && connection.main.isRemoved()
            || !Double.isFinite(timeStep) || timeStep <= 0) return;
        Vector3d cargoAnchor = trolleyAnchor(connection.trolley);
        Vector3d globalAnchor = global(connection.cargo, cargoAnchor);
        Hit hit = project(connection.target, connection.main, globalAnchor);
        var cargoVelocity = Sable.HELPER.getVelocity(level, connection.cargo, vec(cargoAnchor));
        var railVelocity = connection.main == null ? net.minecraft.world.phys.Vec3.ZERO
            : Sable.HELPER.getVelocity(level, connection.main, vec(hit.point()));
        Vector3d worldAxis = direction(connection.main, hit.axis()).normalize();
        double relativeSpeed = new Vector3d(cargoVelocity.x - railVelocity.x,
            cargoVelocity.y - railVelocity.y, cargoVelocity.z - railVelocity.z).dot(worldAxis);
        if (!Double.isFinite(relativeSpeed)) return;
        double retained = Math.pow(AXIAL_VELOCITY_RETAINED_PER_TICK, timeStep * 20);
        double remainingSpeed = relativeSpeed * retained;
        if (Math.abs(remainingSpeed) < AXIAL_STOP_SPEED) remainingSpeed = 0;
        double correction = remainingSpeed - relativeSpeed;
        if (Math.abs(correction) < 1.0E-8) return;
        pipeline(level).addLinearAndAngularVelocity(connection.cargo,
            worldAxis.mul(correction), new Vector3d());
        pipeline(level).wakeUp(connection.cargo);
    }

    private static Hit restored(ServerLevel level, CargoRailTrolleyBlockEntity trolley, ServerSubLevel cargo) {
        Target target = trolley.savedTarget();
        if (target == null) return null;
        ServerSubLevel main = null;
        if (!target.bodyId().equals(WORLD)) {
            var body = SubLevelContainer.getContainer(level).getSubLevel(target.bodyId());
            if (!(body instanceof ServerSubLevel loaded) || !live(loaded)) return null;
            main = loaded;
        }
        if (!loaded(level, target.pos())) return null;
        if (main == cargo || !bodyMatches(level, target, main)
            || !matches(level.getBlockState(target.pos()), target)) {
            trolley.remember(null);
            return null;
        }
        Hit hit = project(target, main, global(cargo, trolleyAnchor(trolley)));
        if (Math.abs(hit.t()) > .6 || hit.distance() > CAPTURE_DISTANCE || !compatible(trolley, cargo, hit)) {
            trolley.remember(null);
            return null;
        }
        return hit;
    }

    private static void update(ServerLevel level, State state, Connection c) {
        if (!live(c.cargo) || c.main != null && !live(c.main)) {
            release(state, c, false);
            return;
        }
        if (owner(level, c.trolley.getBlockPos()) != c.cargo
            || !c.trolley.getBlockState().equals(c.trolleyState)) {
            release(state, c, true);
            return;
        }
        Hit hit = project(c.target, c.main, global(c.cargo, trolleyAnchor(c.trolley)));
        if (hit.distance() > .9 || !compatible(c.trolley, c.cargo, hit)) {
            release(state, c, true);
            return;
        }
        int offset = (int) Math.floor(hit.t() + .5);
        if (Math.abs(offset) > MAX_TRACK_LOOKAHEAD) { release(state, c, true); return; }
        Direction positive = Direction.fromAxisAndDirection(c.target.axis(), Direction.AxisDirection.POSITIVE);
        Target current = new Target(c.target.pos().relative(positive, offset),
            c.target.bodyId(), c.target.axis(), c.target.facing());
        // Check every crossed cell: a fast trolley cannot jump a broken rail or turn onto another run.
        int sign = Integer.signum(offset);
        for (int i = 0; i <= Math.abs(offset); i++) {
            BlockPos pos = c.target.pos().relative(positive, i * sign);
            Target passed = new Target(pos, current.bodyId(), current.axis(), current.facing());
            if (!loaded(level, pos)) { release(state, c, false); return; }
            if (!matches(level.getBlockState(pos), passed) || !bodyMatches(level, passed, c.main)) {
                release(state, c, true);
                return;
            }
        }
        if (!current.equals(c.target)) c.target = current;
        hit = project(c.target, c.main, global(c.cargo, trolleyAnchor(c.trolley)));
        boolean powered = level.getBlockState(c.target.pos()).getValue(CargoRailBlock.POWERED);
        // Unknown track beyond the current cell is a stop boundary, never a new capture target.
        if (hit.t() < -.2 && !loaded(level, c.target.pos().relative(positive.getOpposite()))
            || hit.t() > .2 && !loaded(level, c.target.pos().relative(positive))) powered = false;
        try {
            if (c.alignmentTicks < ALIGNMENT_TICKS) {
                removeHandle(c);
                double progress = (double) ++c.alignmentTicks / ALIGNMENT_TICKS;
                Vector3d cargoAnchor = trolleyAnchor(c.trolley).fma(1 - progress, c.initialOffset);
                Quaterniond rotation = new Quaterniond(c.initialRotation).slerp(c.targetRotation, progress);
                c.handle = pipeline(level).addConstraint(c.main, c.cargo,
                    new FixedConstraintConfiguration(c.capturePoint, cargoAnchor, rotation));
                c.trolley.remember(c.target);
                return;
            }
            if (c.handle == null || !c.handle.isValid() || c.sliding == null || c.sliding != powered) {
                removeHandle(c);
                if (powered) {
                    c.slideOrigin = new Vector3d(hit.point());
                    c.lowerLimit = c.upperLimit = Double.NaN;
                    c.handle = pipeline(level).addConstraint(c.main, c.cargo,
                        new GenericConstraintConfiguration(hit.point(), trolleyAnchor(c.trolley),
                            frame(hit.axis(), hit.normal()), cargoFrame(c.trolley, c.cargo, hit), EnumSet.copyOf(LOCKS)));
                } else {
                    Vector3d anchor = local(c.main, global(c.cargo, trolleyAnchor(c.trolley)));
                    Quaterniond relative = orientation(c.main).invert().mul(orientation(c.cargo));
                    c.handle = pipeline(level).addConstraint(c.main, c.cargo,
                        new FixedConstraintConfiguration(anchor, trolleyAnchor(c.trolley), relative));
                }
                c.sliding = powered;
            }
            updateStopLimits(level, c);
            c.trolley.remember(c.target);
        } catch (RuntimeException error) {
            CargoVerseMod.LOGGER.warn("[StraightRail] Unable to attach trolley at {}", c.trolley.getBlockPos(), error);
            release(state, c, true);
            return;
        }
        emitSlidingSpark(level, c, hit, powered);
    }

    private static void emitSlidingSpark(ServerLevel level, Connection c, Hit hit, boolean powered) {
        if (!powered || c.handle == null || !c.handle.isValid()) {
            c.previousSparkPosition = Double.NaN;
            return;
        }
        // Measure along the rail in its own coordinates, including when the trolley crosses a cell.
        double position = hit.point().dot(hit.axis());
        double travel = position - c.previousSparkPosition;
        c.previousSparkPosition = position;
        if (!Double.isFinite(travel) || Math.abs(travel) < MIN_SPARK_TRAVEL
            || level.players().isEmpty()
            || Math.floorMod(level.getGameTime() + c.trolley.getBlockPos().asLong(), SPARK_INTERVAL_TICKS) != 0) return;

        double trailing = -Math.signum(travel);
        var random = level.getRandom();
        Vector3d side = new Vector3d(hit.axis()).cross(hit.normal()).mul(random.nextBoolean() ? 1 : -1);
        // Start just outside the housing at the trailing end of one of the two guides.
        Vector3d contact = new Vector3d(hit.point()).fma(0.3 * trailing, hit.axis()).fma(0.51, side);
        Vector3d origin = global(c.main, contact);
        Vector3d velocity = direction(c.main, new Vector3d(side).mul(0.08 + random.nextDouble() * 0.06)
            .fma(0.1 * trailing, hit.axis()).fma(0.04, hit.normal()));
        // Vanilla's zero-count particle packet carries one particle with the given velocity.
        level.sendParticles(ModParticles.SPARKS_CONTINUED.get(), origin.x, origin.y, origin.z,
            0, velocity.x, velocity.y, velocity.z, 1.0);
    }

    private static void updateStopLimits(ServerLevel level, Connection c) {
        if (!(c.handle instanceof GenericConstraintHandle sliding) || !c.handle.isValid()) return;
        double lower = stopLimit(level, c.target, c.main, c.slideOrigin, -1);
        double upper = stopLimit(level, c.target, c.main, c.slideOrigin, 1);
        // The joint origin stays fixed while the trolley crosses cells. Refresh limits, not the joint.
        if (Double.compare(lower, c.lowerLimit) != 0 || Double.compare(upper, c.upperLimit) != 0) {
            sliding.setLimit(ConstraintJointAxis.LINEAR_X, lower, upper);
            c.lowerLimit = lower;
            c.upperLimit = upper;
        }
    }

    private static dev.ryanhcode.sable.api.physics.PhysicsPipeline pipeline(ServerLevel level) {
        return SubLevelContainer.getContainer(level).physicsSystem().getPipeline();
    }
    private static Quaterniond orientation(ServerSubLevel body) {
        return body == null ? new Quaterniond() : new Quaterniond(body.logicalPose().orientation());
    }
    private static boolean live(ServerSubLevel body) {
        if (body.isRemoved()) return false;
        var handle = SubLevelContainer.getContainer(body.getLevel()).physicsSystem().getPhysicsHandle(body);
        return handle != null && handle.isValid();
    }
    private static void removeHandle(Connection connection) {
        if (connection.handle != null && connection.handle.isValid()) connection.handle.remove();
        connection.handle = null;
    }
    private static void release(State state, Connection connection, boolean forget) {
        removeHandle(connection);
        state.connections.remove(connection.trolley);
        state.byCargo.remove(connection.cargo.getUniqueId(), connection);
        if (forget) connection.trolley.remember(null);
    }

    /** Called before Sable destroys either native participant; BE removal callbacks are too late. */
    public static void beforeBodyRemoved(ServerSubLevel body, boolean permanentlyRemoved) {
        State state = LEVELS.get(body.getLevel());
        if (state == null) return;
        for (Connection connection : List.copyOf(state.connections.values())) {
            if (connection.cargo == body || connection.main == body) release(state, connection, permanentlyRemoved);
        }
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        State state = LEVELS.remove(level);
        if (state != null) for (Connection connection : state.connections.values()) removeHandle(connection);
    }
    public static boolean attached(CargoRailTrolleyBlockEntity trolley) {
        State state = LEVELS.get(trolley.getLevel());
        return state != null && state.connections.containsKey(trolley);
    }
    public static boolean sliding(CargoRailTrolleyBlockEntity trolley) {
        State state = LEVELS.get(trolley.getLevel());
        Connection connection = state == null ? null : state.connections.get(trolley);
        return connection != null && Boolean.TRUE.equals(connection.sliding)
            && connection.handle != null && connection.handle.isValid();
    }

    private static final class State {
        final Set<CargoRailTrolleyBlockEntity> trolleys = new HashSet<>();
        final Map<CargoRailTrolleyBlockEntity, Connection> connections = new HashMap<>();
        final Map<UUID, Connection> byCargo = new HashMap<>();
        long lastTick = Long.MIN_VALUE;
    }
    private static final class Connection {
        final CargoRailTrolleyBlockEntity trolley;
        final net.minecraft.world.level.block.state.BlockState trolleyState;
        final ServerSubLevel cargo, main;
        final Vector3d capturePoint, initialOffset;
        final Quaterniond initialRotation, targetRotation;
        Target target;
        PhysicsConstraintHandle handle;
        Boolean sliding;
        int alignmentTicks;
        Vector3d slideOrigin;
        double lowerLimit = Double.NaN, upperLimit = Double.NaN;
        double previousSparkPosition = Double.NaN;

        Connection(CargoRailTrolleyBlockEntity trolley, ServerSubLevel cargo, Hit hit) {
            this.trolley = trolley;
            trolleyState = trolley.getBlockState();
            this.cargo = cargo;
            main = hit.main();
            target = hit.target();
            capturePoint = new Vector3d(hit.point());
            initialOffset = global(main, hit.point()).sub(global(cargo, trolleyAnchor(trolley)));
            orientation(cargo).invert().transform(initialOffset);
            initialRotation = orientation(main).invert().mul(orientation(cargo));
            targetRotation = frame(hit.axis(), hit.normal()).mul(cargoFrame(trolley, cargo, hit).invert());
        }
    }
}
