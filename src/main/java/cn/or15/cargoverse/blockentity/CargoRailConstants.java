package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;

import java.util.EnumSet;
import java.util.UUID;

/** Immutable tuning values shared by the rail runtime modules. */
final class CargoRailConstants {
    static final UUID STATIC_WORLD_ID = new UUID(0L, 0L);
    static final double CAPTURE_DISTANCE = 0.60D;
    static final double DETACH_MARGIN = 0.70D;
    static final double MAX_LATERAL_HOLD_ERROR = 1.25D;
    static final double MAX_CAPTURE_RELATIVE_SPEED = 8.0D;
    static final double MAX_CAPTURE_RELATIVE_ANGULAR_SPEED = 2.5D;
    static final double MIN_INTERFACE_RAIL_AXIS_DOT = Math.cos(Math.toRadians(15.0D));
    static final long SEARCH_INTERVAL = 5L;
    static final long RECAPTURE_COOLDOWN = 20L;
    static final int RESTORE_BUDGET_PER_TICK = 32;
    static final long RESTORE_MAX_BACKOFF = 200L;
    static final double CAPTURE_ENDPOINT_RANGE = 0.85D;
    static final double INTERFACE_INDEX_CELL_SIZE = 4.0D;
    static final int ALIGNMENT_TICKS = 8;
    static final double RAIL_DAMPING_RETAINED_VELOCITY = 0.90D;
    static final double RAIL_DAMPING_STOP_THRESHOLD = 0.02D;

    static final EnumSet<ConstraintJointAxis> SLIDING_LOCKS = EnumSet.of(
        ConstraintJointAxis.LINEAR_Y,
        ConstraintJointAxis.LINEAR_Z,
        ConstraintJointAxis.ANGULAR_X,
        ConstraintJointAxis.ANGULAR_Y,
        ConstraintJointAxis.ANGULAR_Z
    );

    private CargoRailConstants() {
    }
}
