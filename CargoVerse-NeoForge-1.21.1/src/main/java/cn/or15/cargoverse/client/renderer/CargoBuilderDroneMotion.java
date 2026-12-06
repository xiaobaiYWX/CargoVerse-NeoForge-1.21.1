package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Pure local-space choreography. No entities, path searches, world scans or server mutations. */
public final class CargoBuilderDroneMotion {
    static final double MODEL_CENTER = 8.5;
    static final Vec3 WELDER_PIVOT = new Vec3(MODEL_CENTER, 1, 11);
    private static final double WELDER_TIP_Y = 8;

    private static final double CLEARANCE = 1.1;
    private static final double CORNER_LENGTH = Math.PI * CLEARANCE / 2;
    private static final double WORK_SIDE_GAP = 1.25;

    /** A rounded rectangle, measured in blocks along its perimeter. */
    record Track(Vec3 origin, int width, int height, int depth) {
        double length() { return 2.0 * (width + depth) + 4 * CORNER_LENGTH; }

        Vec3 position(double distance, double altitude) {
            double perimeter = length();
            double along = distance % perimeter;
            if (along < 0) along += perimeter;
            for (int side = 0; side < 4; side++) {
                int sideLength = side % 2 == 0 ? width : depth;
                if (along < sideLength) {
                    return switch (side) {
                        case 0 -> origin.add(along, altitude, -CLEARANCE);
                        case 1 -> origin.add(width + CLEARANCE, altitude, along);
                        case 2 -> origin.add(width - along, altitude, depth + CLEARANCE);
                        default -> origin.add(-CLEARANCE, altitude, depth - along);
                    };
                }
                along -= sideLength;
                if (along < CORNER_LENGTH || side == 3) {
                    double angle = (side - 1) * Math.PI / 2 + along / CLEARANCE;
                    double x = side < 2 ? width : 0;
                    double z = side == 1 || side == 2 ? depth : 0;
                    return origin.add(x + CLEARANCE * Math.cos(angle), altitude,
                        z + CLEARANCE * Math.sin(angle));
                }
                along -= CORNER_LENGTH;
            }
            throw new AssertionError("Invalid perimeter position");
        }

        double faceCenter(Direction facing) {
            return switch (facing) {
                case NORTH -> width / 2.0;
                case EAST -> width + CORNER_LENGTH + depth / 2.0;
                case SOUTH -> width + depth + 2 * CORNER_LENGTH + width / 2.0;
                default -> 2 * width + depth + 3 * CORNER_LENGTH + depth / 2.0;
            };
        }

        double altitude(RandomSource random) {
            return Mth.lerp(random.nextDouble(), 0.6, height + 0.25);
        }

        Vec3 weldPoint(Vec3 drone) {
            return new Vec3(
                Mth.clamp(drone.x, origin.x + 0.1, origin.x + width - 0.1),
                drone.y - 0.45,
                Mth.clamp(drone.z, origin.z + 0.1, origin.z + depth - 0.1));
        }

        Landing landing(Vec3 from, Vec3 dock) {
            var footprint = new AABB(origin.x - 0.3, -1, origin.z - 0.3,
                origin.x + width + 0.3, 1, origin.z + depth + 0.3);
            boolean overCargo = footprint.clip(new Vec3(from.x, 0, from.z), new Vec3(dock.x, 0, dock.z)).isPresent();
            return new Landing(from, dock, overCargo, origin.y + height + 0.75);
        }
    }

    record Landing(Vec3 from, Vec3 dock, boolean overCargo, double clearanceY) {
        int duration() { return overCargo ? 56 : 28; }

        Vec3 position(double elapsed) {
            if (!overCargo) return travel(from, dock, elapsed / duration());
            var raised = new Vec3(from.x, clearanceY, from.z);
            var aboveDock = new Vec3(dock.x, clearanceY, dock.z);
            if (elapsed < 14) return from.lerp(raised, smooth(elapsed / 14));
            if (elapsed < 42) return raised.lerp(aboveDock, smooth((elapsed - 14) / 28));
            return aboveDock.lerp(dock, smooth((elapsed - 42) / 14));
        }
    }

    record WorkPose(Vec3 position, boolean welding) {}

    /** Shares the perimeter distance between drones while assigning separate heights and weld times. */
    static final class WorkRoute {
        private static final int WELD_STAGGER = 6;

        private record Stop(double offset, double leftAltitude, double rightAltitude) {
            double altitude(int drone) { return drone == 0 ? leftAltitude : rightAltitude; }
        }

        private final Track track;
        private final RandomSource random;
        private final double nearCenter;
        private final double farLimit;
        private final Stop first;
        private Stop from;
        private Stop to;
        private double departed;
        private double arrives;
        private double leaves = 26;
        private boolean towardFarSide = true;

        WorkRoute(Track track, Direction facing, long seed) {
            this.track = track;
            random = RandomSource.create(seed);
            nearCenter = track.faceCenter(facing);
            farLimit = track.length() / 2 - WORK_SIDE_GAP;
            first = stopAt(WORK_SIDE_GAP + random.nextDouble() * Math.min(1, (farLimit - WORK_SIDE_GAP) / 4));
            to = first;
        }

        Vec3 firstPosition(int drone) {
            return position(first.offset, first.altitude(drone), drone);
        }

        WorkPose sample(double ticks, int drone) {
            while (ticks >= leaves) chooseNextStop();
            if (ticks >= arrives) {
                boolean welding = drone == 0 ? ticks < leaves - WELD_STAGGER : ticks >= arrives + WELD_STAGGER;
                return new WorkPose(position(to.offset, to.altitude(drone), drone), welding);
            }

            double t = smooth((ticks - departed) / (arrives - departed));
            return new WorkPose(position(Mth.lerp(t, from.offset, to.offset),
                Mth.lerp(t, from.altitude(drone), to.altitude(drone)), drone), false);
        }

        private Vec3 position(double offset, double altitude, int drone) {
            return track.position(nearCenter + (drone == 0 ? -offset : offset), altitude);
        }

        private Stop stopAt(double offset) {
            return new Stop(offset, track.altitude(random), track.altitude(random));
        }

        private void chooseNextStop() {
            from = to;
            double limit = towardFarSide ? farLimit : WORK_SIDE_GAP;
            double step = Math.min(8, (farLimit - WORK_SIDE_GAP) * 0.55) * (0.55 + random.nextDouble() * 0.45);
            double offset = towardFarSide ? Math.min(from.offset + step, limit) : Math.max(from.offset - step, limit);
            if (offset == limit) towardFarSide = !towardFarSide;
            to = stopAt(offset);
            departed = leaves;
            double climb = Math.max(Math.abs(to.leftAltitude - from.leftAltitude),
                Math.abs(to.rightAltitude - from.rightAltitude));
            arrives = departed + Math.max(20, Math.ceil(5 * Math.hypot(to.offset - from.offset, climb)));
            leaves = arrives + 20 + WELD_STAGGER + random.nextInt(9);
        }
    }

    public static Vec3 dock(Direction facing, int side) {
        return WorldUiSurfaceTransforms.rotatePointForFacing(
                new Vec3(side == 0 ? -0.5 : 1.5, 0.5, 0.5), facing);
    }

    static Vec3 weldingNozzle(Vec3 droneOrigin, float yaw, float toolPitch) {
        var nozzle = new Vector3f(0, (float) (WELDER_TIP_Y - WELDER_PIVOT.y), 0)
                .rotateX(toolPitch * Mth.DEG_TO_RAD)
                .add(0, (float) WELDER_PIVOT.y, (float) (WELDER_PIVOT.z - MODEL_CENTER))
                .rotateY(yaw * Mth.DEG_TO_RAD);
        return droneOrigin.add(nozzle.x / 16.0, nozzle.y / 16.0, nozzle.z / 16.0);
    }

    public static Vec3 travel(Vec3 from, Vec3 to, double amount) {
        double t = smooth(amount);
        return from.lerp(to, t).add(0, Math.sin(Math.PI * t) * 0.65, 0);
    }

    public static double smooth(double t) {
        t = clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double clamp(double n, double low, double high) {
        return Math.max(low, Math.min(high, n));
    }

    private CargoBuilderDroneMotion() {}
}
