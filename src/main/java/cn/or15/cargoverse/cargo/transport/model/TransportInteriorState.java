package cn.or15.cargoverse.cargo.transport.model;

/** Readings still used by mechanical and light conditions. Null means unknown. */
public record TransportInteriorState(Integer light, Structure structure) {
    public static final TransportInteriorState UNKNOWN = new TransportInteriorState(null, Structure.UNKNOWN);

    public TransportInteriorState {
        if (light != null) TransportProperties.level(light, 0, 15);
        java.util.Objects.requireNonNull(structure);
    }

    /** Mechanical readings are independent: orientation control must not erase velocity changes. */
    public record Structure(Double velocityChange, Double tiltDegrees) {
        public static final Structure UNKNOWN = new Structure(null, null);
        public Structure {
            if (velocityChange != null) {
                TransportProperties.finite(velocityChange);
                if (velocityChange < 0) throw new IllegalArgumentException("Negative velocity change magnitude");
            }
            if (tiltDegrees != null) {
                TransportProperties.finite(tiltDegrees);
                if (tiltDegrees < 0 || tiltDegrees > 180) throw new IllegalArgumentException("Tilt outside 0..180 degrees");
            }
        }
    }

}
