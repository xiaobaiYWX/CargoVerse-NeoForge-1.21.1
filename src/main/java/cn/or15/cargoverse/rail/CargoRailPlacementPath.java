package cn.or15.cargoverse.rail;

import cn.or15.cargoverse.block.CargoRailBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Deterministic line/quarter-circle/line geometry shared by preview and server. */
public record CargoRailPlacementPath(List<RailCell> cells, Kind kind, Arc arc,
                                     Vec3 startPoint, Vec3 endPoint,
                                     Direction mountingFace) {
    public static final int TURN_RADIUS = 3;
    /** Maximum centre-line length of one node-to-node rail section. */
    public static final double MAX_PATH_LENGTH = 16.0D;
    public static final int MAX_PLACEMENT_BLOCKS = 128;
    private static final double SAMPLE_STEP = 0.25D;

    public enum Kind { STRAIGHT, L_TURN }
    public enum Validation { VALID, OBSTRUCTED, INVALID }
    public record RailCell(BlockPos pos, Direction.Axis axis) {}
    public record Arc(Vec3 center, Vec3 entry, Vec3 exit) {}

    public static CargoRailPlacementPath solve(BlockPos start, Direction.Axis startAxis,
                                               Direction startFace, BlockPos end,
                                               Direction.Axis endAxis, Direction endFace) {
        if (start == null || end == null || start.equals(end) || startAxis == null || endAxis == null
            || startFace == null || endFace == null
            || startAxis == startFace.getAxis() || endAxis == endFace.getAxis()) return null;
        // Changing mounting planes is one complete turn. It therefore needs
        // different entry/exit tangents and may not add a second planar turn.
        if (startFace != endFace && startAxis == endAxis) return null;
        Vec3 startPoint = nodeAnchor(start, startFace);
        Vec3 endPoint = nodeAnchor(end, endFace);
        if (startAxis == endAxis) {
            CargoRailPlacementPath straight = solveStraight(start, startAxis, startFace,
                startPoint, end, endPoint);
            return straight != null && straight.length() <= MAX_PATH_LENGTH ? straight : null;
        }

        Direction.Axis remaining = remainingAxis(startAxis, endAxis);
        if (Math.abs(component(startPoint, remaining) - component(endPoint, remaining)) > 1.0E-6D) return null;
        List<Candidate> candidates = new ArrayList<>();
        for (int firstSign : new int[]{-1, 1}) {
            for (int secondSign : new int[]{-1, 1}) {
                CargoRailPlacementPath path = solveTurn(start, startAxis, startFace, startPoint,
                end, endAxis, endFace, endPoint, firstSign, secondSign);
                if (path != null && path.cells.size() <= MAX_PLACEMENT_BLOCKS
                    && path.length() <= MAX_PATH_LENGTH) {
                    candidates.add(new Candidate(path, pathLength(path)));
                }
            }
        }
        return candidates.stream().min(Comparator.comparingDouble(Candidate::score))
            .map(Candidate::path).orElse(null);
    }

    private static CargoRailPlacementPath solveStraight(BlockPos start, Direction.Axis axis,
                                                        Direction mountingFace, Vec3 from,
                                                        BlockPos end, Vec3 to) {
        for (Direction.Axis other : Direction.Axis.values()) {
            if (other != axis && Math.abs(component(from, other) - component(to, other)) > 1.0E-6D) return null;
        }
        Map<BlockPos, Direction.Axis> cells = new LinkedHashMap<>();
        addSampledLine(cells, from, to, axis);
        cells.put(start.immutable(), axis); cells.put(end.immutable(), axis);
        if (cells.size() > MAX_PLACEMENT_BLOCKS) return null;
        return new CargoRailPlacementPath(toCells(cells), Kind.STRAIGHT, null, from, to, mountingFace);
    }

    private static CargoRailPlacementPath solveTurn(BlockPos start, Direction.Axis startAxis,
                                                     Direction startFace, Vec3 startPoint,
                                                     BlockPos end, Direction.Axis endAxis,
                                                     Direction endFace, Vec3 endPoint,
                                                     int startRadialSign, int endRadialSign) {
        double radius = TURN_RADIUS;
        Vec3 center = with(with(startPoint, startAxis,
            component(endPoint, startAxis) + endRadialSign * radius), endAxis,
            component(startPoint, endAxis) + startRadialSign * radius);
        Vec3 entry = with(center, endAxis, component(startPoint, endAxis));
        Vec3 exit = with(center, startAxis, component(endPoint, startAxis));
        Vec3 startRadial = entry.subtract(center);
        Vec3 endRadial = exit.subtract(center);
        if (Math.abs(startRadial.length() - radius) > 1.0E-6D
            || Math.abs(endRadial.length() - radius) > 1.0E-6D
            || !sameDirection(entry.subtract(startPoint), endRadial)
            || !sameDirection(endPoint.subtract(exit), startRadial.scale(-1.0D))) return null;

        Map<BlockPos, Direction.Axis> cells = new LinkedHashMap<>();
        addSampledLine(cells, startPoint, entry, startAxis);
        int samples = Math.max(12, (int) Math.ceil(radius * Math.PI * 0.5D / SAMPLE_STEP));
        Vec3 previous = entry;
        for (int i = 1; i <= samples; i++) {
            double angle = Math.PI * 0.5D * i / samples;
            Vec3 current = center.add(startRadial.scale(Math.cos(angle))).add(endRadial.scale(Math.sin(angle)));
            addSample(cells, previous, current);
            previous = current;
        }
        addSampledLine(cells, exit, endPoint, endAxis);
        cells.put(start.immutable(), startAxis); cells.put(end.immutable(), endAxis);
        if (cells.size() > MAX_PLACEMENT_BLOCKS) return null;
        return new CargoRailPlacementPath(toCells(cells), Kind.L_TURN,
            new Arc(center, entry, exit), startPoint, endPoint,
            startFace == endFace ? startFace : null);
    }

    public Validation validate(LevelReader level, BlockPos startHit, BlockPos endHit) {
        return validate(level, startHit, endHit, false);
    }

    public Validation validate(LevelReader level, BlockPos startHit, BlockPos endHit,
                               boolean plannedEndNode) {
        if (cells.isEmpty()) return Validation.INVALID;
        for (RailCell cell : cells) {
            BlockPos pos = cell.pos();
            BlockState state = level.getBlockState(pos);
            if (pos.equals(startHit) || pos.equals(endHit)) {
                if (state.getBlock() instanceof CargoRailBlock) continue;
                if (plannedEndNode && pos.equals(endHit) && state.canBeReplaced()) continue;
                return Validation.INVALID;
            }
            if (!state.canBeReplaced()) return Validation.OBSTRUCTED;
            // The visible freight rail is three blocks wide.  Checking only
            // its mathematical centre line let the preview stay green while
            // either rail body intersected a solid block.  For paths on one
            // mounting plane, also sweep the two lateral rail cells.
            if (mountingFace != null) {
                Direction.Axis lateralAxis = remainingAxis(cell.axis(), mountingFace.getAxis());
                if (!level.getBlockState(pos.relative(Direction.get(Direction.AxisDirection.POSITIVE,
                        lateralAxis))).canBeReplaced()
                    || !level.getBlockState(pos.relative(Direction.get(Direction.AxisDirection.NEGATIVE,
                        lateralAxis))).canBeReplaced()) {
                    return Validation.OBSTRUCTED;
                }
            }
        }
        return Validation.VALID;
    }

    private static void addSampledLine(Map<BlockPos, Direction.Axis> cells, Vec3 from, Vec3 to,
                                       Direction.Axis axis) {
        int steps = Math.max(1, (int) Math.ceil(from.distanceTo(to) / SAMPLE_STEP));
        for (int i = 0; i <= steps; i++) cells.put(BlockPos.containing(from.lerp(to, i / (double) steps)), axis);
    }

    private static void addSample(Map<BlockPos, Direction.Axis> cells, Vec3 from, Vec3 to) {
        Vec3 delta = to.subtract(from);
        Direction.Axis axis = dominantAxis(delta);
        cells.put(BlockPos.containing(to), axis);
    }

    private static Direction.Axis dominantAxis(Vec3 vector) {
        double x = Math.abs(vector.x), y = Math.abs(vector.y), z = Math.abs(vector.z);
        return x >= y && x >= z ? Direction.Axis.X : y >= z ? Direction.Axis.Y : Direction.Axis.Z;
    }

    private static boolean sameDirection(Vec3 first, Vec3 second) {
        if (first.lengthSqr() < 1.0E-8D) return true;
        return first.normalize().dot(second.normalize()) > 0.999D;
    }
    private static Direction.Axis remainingAxis(Direction.Axis first, Direction.Axis second) {
        for (Direction.Axis axis : Direction.Axis.values()) if (axis != first && axis != second) return axis;
        throw new IllegalArgumentException("Axes must differ");
    }

    public static Vec3 nodeAnchor(BlockPos pos, Direction face) {
        return pos.getCenter().add(face.getStepX() * 0.5D, face.getStepY() * 0.5D, face.getStepZ() * 0.5D);
    }

    private static double component(Vec3 value, Direction.Axis axis) {
        return switch (axis) { case X -> value.x; case Y -> value.y; case Z -> value.z; };
    }

    private static Vec3 with(Vec3 value, Direction.Axis axis, double component) {
        return switch (axis) {
            case X -> new Vec3(component, value.y, value.z);
            case Y -> new Vec3(value.x, component, value.z);
            case Z -> new Vec3(value.x, value.y, component);
        };
    }

    private static List<RailCell> toCells(Map<BlockPos, Direction.Axis> values) {
        return values.entrySet().stream().map(entry -> new RailCell(entry.getKey(), entry.getValue())).toList();
    }

    private static double pathLength(CargoRailPlacementPath path) {
        if (path.arc == null) return path.startPoint.distanceTo(path.endPoint);
        return path.startPoint.distanceTo(path.arc.entry) + TURN_RADIUS * Math.PI * 0.5D
            + path.arc.exit.distanceTo(path.endPoint);
    }

    public double length() { return pathLength(this); }

    private record Candidate(CargoRailPlacementPath path, double score) {}
}
