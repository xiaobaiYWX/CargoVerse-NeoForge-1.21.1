package cn.or15.cargoverse.rail;

import cn.or15.cargoverse.block.CargoRailBlock;
import cn.or15.cargoverse.block.CargoRailInterfaceBlock;
import cn.or15.cargoverse.block.CargoRailStopBlock;
import cn.or15.cargoverse.blockentity.CargoRailTrolleyBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import java.util.UUID;

/** Model anchors and bounded, world-space search. No rail graph, node or per-rail registry. */
final class StraightRailGeometry {
    static final UUID WORLD = new UUID(0, 0);
    static final double CAPTURE_DISTANCE = 0.60;
    static final double ANGLE_DOT = Math.cos(Math.toRadians(15));
    static final int MAX_TRACK_LOOKAHEAD = 64;
    private static final double UNBOUNDED_TRAVEL = 1.0E9;

    record Hit(StraightRailTrolleys.Target target, ServerSubLevel main, Vector3d point,
               Vector3d axis, Vector3d normal, double distance, double t) {}

    private StraightRailGeometry() {}

    static SubLevel owner(ServerLevel level, BlockPos pos) {
        return Sable.HELPER.getContaining(level, pos);
    }
    static Vector3d vector(Direction direction) {
        return new Vector3d(direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }
    static Vector3d axis(Direction.Axis axis) {
        return vector(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE));
    }
    static Vector3d centre(BlockPos pos) {
        return new Vector3d(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
    }
    static Vector3d global(SubLevel body, Vector3d point) {
        return body == null ? new Vector3d(point) : body.logicalPose().transformPosition(point, new Vector3d());
    }
    static Vector3d local(SubLevel body, Vector3d point) {
        return body == null ? new Vector3d(point) : body.logicalPose().transformPositionInverse(point, new Vector3d());
    }
    static Vector3d direction(SubLevel body, Vector3d vector) {
        return body == null ? new Vector3d(vector)
            : new Quaterniond(body.logicalPose().orientation()).transform(new Vector3d(vector));
    }
    static Vector3d trolleyAnchor(CargoRailTrolleyBlockEntity trolley) {
        return centre(trolley.getBlockPos()).fma(.5,
            vector(trolley.getBlockState().getValue(CargoRailInterfaceBlock.FACING)));
    }
    static Vector3d railOrigin(StraightRailTrolleys.Target target) {
        // Shift the gripping line four model pixels toward the base from its former +2px offset.
        return centre(target.pos()).fma(-2.0 / 16, vector(target.facing()));
    }
    static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }
    static boolean matches(BlockState state, StraightRailTrolleys.Target target) {
        return state.getBlock() instanceof CargoRailBlock
            && state.getValue(CargoRailBlock.AXIS) == target.axis()
            && state.getValue(CargoRailBlock.FACING) == target.facing();
    }
    static boolean bodyMatches(ServerLevel level, StraightRailTrolleys.Target target, ServerSubLevel main) {
        SubLevel live = owner(level, target.pos());
        return main == null ? live == null : live == main && !main.isRemoved();
    }

    /** Search only the same loaded, unbroken run; a bumper is a boundary, never a track cell. */
    static double stopLimit(ServerLevel level, StraightRailTrolleys.Target target, ServerSubLevel main,
                            Vector3d constraintOrigin, int sign) {
        Vector3d tangent = axis(target.axis());
        Direction step = Direction.fromAxisAndDirection(target.axis(),
            sign > 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
        for (int distance = 1; distance <= MAX_TRACK_LOOKAHEAD; distance++) {
            BlockPos pos = target.pos().relative(step, distance);
            if (!loaded(level, pos)) break;
            var candidate = new StraightRailTrolleys.Target(pos, target.bodyId(), target.axis(), target.facing());
            if (!bodyMatches(level, candidate, main)) break;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof CargoRailStopBlock
                && state.getValue(CargoRailBlock.AXIS) == target.axis()
                && state.getValue(CargoRailBlock.FACING) == target.facing()) {
                // Keep the trolley anchor inside the last actual rail, with a small solver margin.
                return railOrigin(candidate).sub(constraintOrigin).dot(tangent) - sign * .51;
            }
            if (!matches(state, candidate)) break;
        }
        // Finite values avoid infinities being passed to the native physics backend.
        return sign * UNBOUNDED_TRAVEL;
    }
    static Hit project(StraightRailTrolleys.Target target, ServerSubLevel main, Vector3d globalAnchor) {
        Vector3d offset = local(main, globalAnchor).sub(railOrigin(target));
        Vector3d axis = axis(target.axis());
        double t = offset.dot(axis);
        Vector3d point = railOrigin(target).fma(t, axis);
        return new Hit(target, main, point, axis, vector(target.facing()),
            offset.fma(-t, axis).length(), t);
    }

    static Hit nearest(ServerLevel level, CargoRailTrolleyBlockEntity trolley, ServerSubLevel cargo) {
        Vector3d anchor = global(cargo, trolleyAnchor(trolley));
        Hit best = searchBody(level, trolley, cargo, null, anchor, null);
        var query = new BoundingBox3d(anchor.x - 2, anchor.y - 2, anchor.z - 2,
            anchor.x + 2, anchor.y + 2, anchor.z + 2);
        for (SubLevel candidate : SubLevelContainer.getContainer(level).queryIntersecting(query)) {
            if (candidate instanceof ServerSubLevel main && main != cargo && !main.isRemoved())
                best = searchBody(level, trolley, cargo, main, anchor, best);
        }
        return best;
    }

    private static Hit searchBody(ServerLevel level, CargoRailTrolleyBlockEntity trolley,
                                  ServerSubLevel cargo, ServerSubLevel main, Vector3d anchor, Hit best) {
        Vector3d local = local(main, anchor);
        BlockPos centre = BlockPos.containing(local.x, local.y, local.z);
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-1, -1, -1), centre.offset(1, 1, 1))) {
            if (!loaded(level, pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CargoRailBlock) || !state.getValue(CargoRailBlock.POWERED)) continue;
            Direction.Axis axis = state.getValue(CargoRailBlock.AXIS);
            Direction face = state.getValue(CargoRailBlock.FACING);
            if (axis == face.getAxis()) continue;
            var target = new StraightRailTrolleys.Target(pos.immutable(),
                main == null ? WORLD : main.getUniqueId(), axis, face);
            if (!bodyMatches(level, target, main)) continue;
            Hit hit = project(target, main, anchor);
            // The whole cell is an entry surface. Never capture across a gap or beyond its ends.
            if (Math.abs(hit.t()) > .5001 || hit.distance() > CAPTURE_DISTANCE
                || !compatible(trolley, cargo, hit) || !safeVelocity(level, cargo, trolley, hit)) continue;
            if (best == null || hit.distance() < best.distance()) best = hit;
        }
        return best;
    }

    static boolean compatible(CargoRailTrolleyBlockEntity trolley, ServerSubLevel cargo, Hit hit) {
        var state = trolley.getBlockState();
        Vector3d cargoAxis = direction(cargo, axis(state.getValue(CargoRailInterfaceBlock.AXIS)));
        Vector3d cargoNormal = direction(cargo, vector(state.getValue(CargoRailInterfaceBlock.FACING)));
        return Math.abs(cargoAxis.dot(direction(hit.main(), hit.axis()))) >= ANGLE_DOT
            && cargoNormal.dot(direction(hit.main(), hit.normal())) <= -ANGLE_DOT;
    }
    static boolean safeVelocity(ServerLevel level, ServerSubLevel cargo,
                                CargoRailTrolleyBlockEntity trolley, Hit hit) {
        Vec3 railVelocity = hit.main() == null ? Vec3.ZERO : Sable.HELPER.getVelocity(level, hit.main(), vec(hit.point()));
        Vec3 cargoVelocity = Sable.HELPER.getVelocity(level, cargo, vec(trolleyAnchor(trolley)));
        return railVelocity.distanceTo(cargoVelocity) <= 8
            && new Vector3d(hit.main() == null ? new Vector3d() : hit.main().latestAngularVelocity)
                .sub(cargo.latestAngularVelocity).length() <= 2.5;
    }
    static Vec3 vec(Vector3d point) { return new Vec3(point.x, point.y, point.z); }

    static Quaterniond frame(Vector3d axis, Vector3d normal) {
        Vector3d x = new Vector3d(axis).normalize();
        Vector3d y = new Vector3d(normal).fma(-normal.dot(x), x).normalize();
        Vector3d z = new Vector3d(x).cross(y).normalize();
        Matrix3d basis = new Matrix3d();
        basis.setColumn(0, x); basis.setColumn(1, y); basis.setColumn(2, z);
        return new Quaterniond().setFromNormalized(basis).normalize();
    }
    static Quaterniond cargoFrame(CargoRailTrolleyBlockEntity trolley, ServerSubLevel cargo, Hit hit) {
        Vector3d x = axis(trolley.getBlockState().getValue(CargoRailInterfaceBlock.AXIS));
        if (direction(cargo, x).dot(direction(hit.main(), hit.axis())) < 0) x.negate();
        return frame(x, vector(trolley.getBlockState().getValue(CargoRailInterfaceBlock.FACING)).negate());
    }
}
